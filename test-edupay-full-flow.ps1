param(
    [Parameter(Mandatory = $true)]
    [long]$CourseId,

    [Parameter(Mandatory = $true)]
    [string]$CourseTitle,

    [Parameter(Mandatory = $true)]
    [decimal]$UnitPrice,

    [string]$Currency = "USD",

    [string]$Username = "instructor1",

    [Parameter(Mandatory = $true)]
    [string]$Password,

    [switch]$CompletePayment,

    [switch]$SkipCart
)

$ErrorActionPreference = "Stop"
$BaseUrl = "http://localhost:8080"
$PaymentBaseUrl = "http://localhost:8085"
$KeycloakUrl = "http://localhost:8180"
$script:Passed = 0
$script:Failed = 0
$script:Skipped = 0

function Write-Result {
    param(
        [string]$Name,
        [ValidateSet("PASS", "FAIL", "SKIP", "INFO")]
        [string]$Status,
        [string]$Details = ""
    )

    $color = switch ($Status) {
        "PASS" { "Green" }
        "FAIL" { "Red" }
        "SKIP" { "Yellow" }
        default { "Cyan" }
    }

    Write-Host ("[{0}] {1}{2}" -f $Status, $Name, $(if ($Details) { " - $Details" } else { "" })) -ForegroundColor $color

    switch ($Status) {
        "PASS" { $script:Passed++ }
        "FAIL" { $script:Failed++ }
        "SKIP" { $script:Skipped++ }
    }
}

function Invoke-Check {
    param(
        [string]$Name,
        [scriptblock]$Action
    )

    try {
        $result = & $Action
        Write-Result $Name "PASS"
        return $result
    }
    catch {
        Write-Result $Name "FAIL" $_.Exception.Message
        return $null
    }
}

function Invoke-Api {
    param(
        [Parameter(Mandatory = $true)]
        [string]$Method,

        [Parameter(Mandatory = $true)]
        [string]$Url,

        [hashtable]$Headers = @{},

        [object]$Body
    )

    $params = @{
        Method      = $Method
        Uri         = $Url
        Headers     = $Headers
        ErrorAction = "Stop"
    }

    if ($null -ne $Body) {
        $params.ContentType = "application/json"
        $params.Body = ConvertTo-Json -InputObject $Body -Depth 20
    }

    Invoke-RestMethod @params
}

function Wait-ForCondition {
    param(
        [scriptblock]$Condition,
        [int]$Attempts = 12,
        [int]$DelaySeconds = 2
    )

    for ($i = 0; $i -lt $Attempts; $i++) {
        try {
            $value = & $Condition
            if ($value) { return $value }
        }
        catch {
            # Retry while asynchronous service/event processing settles.
        }

        Start-Sleep -Seconds $DelaySeconds
    }

    return $null
}

Write-Host "`n========== EDUPAY FULL-FLOW API TEST ==========" -ForegroundColor Cyan
Write-Host "Course ID: $CourseId"
Write-Host "Course title: $CourseTitle"
Write-Host "Unit price: $UnitPrice $Currency"
Write-Host "Payment completion enabled: $CompletePayment"

# 1. Obtain a Keycloak access token.
$token = Invoke-Check "Authenticate against Keycloak" {
    $response = Invoke-RestMethod `
        -Method Post `
        -Uri "$KeycloakUrl/realms/edupay/protocol/openid-connect/token" `
        -ContentType "application/x-www-form-urlencoded" `
        -Body @{
            grant_type = "password"
            client_id  = "edupay-api"
            username   = $Username
            password   = $Password
            scope      = "openid"
        }

    if ([string]::IsNullOrWhiteSpace($response.access_token)) {
        throw "Keycloak did not return an access token."
    }

    $response.access_token
}

if (-not $token) {
    Write-Host "`nCannot continue without a token." -ForegroundColor Red
    exit 1
}

$headers = @{ Authorization = "Bearer $token" }

# 2. Verify user identity and service availability.
$user = Invoke-Check "Read current user through gateway" {
    Invoke-Api GET "$BaseUrl/api/v1/users/me" $headers
}

if (-not $user) {
    Write-Host "`nCannot establish the current user. Stopping." -ForegroundColor Red
    exit 1
}

Write-Result "Current user response received" "INFO"

# 3. Add the selected course to the cart, then verify the cart.
if (-not $SkipCart) {
    $cart = Invoke-Check "Add course to cart" {
        Invoke-Api POST "$BaseUrl/api/v1/cart/items" $headers @{
            courseId = $CourseId
        }
    }

    if ($cart) {
        $cartCheck = Invoke-Check "Read cart" {
            Invoke-Api GET "$BaseUrl/api/v1/cart" $headers
        }

        if ($cartCheck -and $cartCheck.items) {
            $found = @($cartCheck.items | Where-Object {
                [long]$_.courseId -eq $CourseId
            }).Count -gt 0

            if ($found) {
                Write-Result "Cart contains selected course" "PASS"
            }
            else {
                Write-Result "Cart contains selected course" "FAIL" "Course ID $CourseId not found"
            }
        }
        else {
            Write-Result "Cart contains selected course" "FAIL" "Cart response had no items"
        }
    }
}
else {
    Write-Result "Cart checks" "SKIP" "SkipCart was specified"
}

# 4. Create an order.
$orderRequest = @{
    items = @(
        @{
            courseId    = $CourseId
            courseTitle = $CourseTitle
            unitPrice   = $UnitPrice
            quantity    = 1
        }
    )
}

$order = Invoke-Check "Create order" {
    Invoke-Api POST "$BaseUrl/api/v1/orders" $headers $orderRequest
}

if (-not $order -or -not $order.id) {
    Write-Host "`nOrder creation failed. Later payment and enrollment tests cannot run." -ForegroundColor Red
    Write-Host "Check the order service logs and its request validation." -ForegroundColor Yellow
    exit 1
}

$orderId = [long]$order.id
Write-Result "Capture order ID" "INFO" "$orderId"

# 5. Read the newly created order and check its total.
$orderRead = Invoke-Check "Read created order" {
    Invoke-Api GET "$BaseUrl/api/v1/orders/$orderId" $headers
}

if ($orderRead) {
    if ([long]$orderRead.id -ne $orderId) {
        Write-Result "Order ID matches" "FAIL"
    }
    else {
        Write-Result "Order ID matches" "PASS"
    }

    if ($null -ne $orderRead.totalAmount) {
        Write-Result "Order total returned" "PASS" "$($orderRead.totalAmount) $($orderRead.currency)"
    }
    else {
        Write-Result "Order total returned" "FAIL" "totalAmount was missing"
    }
}

# 6. Create a payment using the order's returned total.
$amount = if ($orderRead -and $null -ne $orderRead.totalAmount) {
    [decimal]$orderRead.totalAmount
}
else {
    [decimal]$UnitPrice
}

$currencyToUse = if ($orderRead -and $orderRead.currency) {
    [string]$orderRead.currency
}
else {
    $Currency
}

$idempotencyKey = "edupay-e2e-$([guid]::NewGuid().ToString('N'))"

$payment = Invoke-Check "Create payment with Idempotency-Key" {
    Invoke-Api POST "$BaseUrl/api/v1/payments" `
        ($headers + @{ "Idempotency-Key" = $idempotencyKey }) @{
            orderId = $orderId
            amount  = $amount
            currency = $currencyToUse
        }
}

if (-not $payment -or -not $payment.id) {
    Write-Host "`nPayment creation failed. Check payment/order validation and service logs." -ForegroundColor Red
    exit 1
}

$paymentId = [long]$payment.id
Write-Result "Capture payment ID" "INFO" "$paymentId"
Write-Result "Initial payment status" "INFO" "$($payment.status)"

if ($payment.orderId -and [long]$payment.orderId -ne $orderId) {
    Write-Result "Payment references created order" "FAIL"
}
else {
    Write-Result "Payment references created order" "PASS"
}

# 7. Read payment back through the gateway.
$paymentRead = Invoke-Check "Read payment" {
    Invoke-Api GET "$BaseUrl/api/v1/payments/$paymentId" $headers
}

if ($paymentRead -and [long]$paymentRead.orderId -eq $orderId) {
    Write-Result "Payment/order relationship" "PASS"
}
elseif ($paymentRead) {
    Write-Result "Payment/order relationship" "FAIL"
}

# 8. Completion is deliberately opt-in because it changes state.
if ($CompletePayment) {
    if ([string]::IsNullOrWhiteSpace($payment.checkoutUrl)) {
        Write-Result "Complete mock checkout" "FAIL" "Payment response has no checkoutUrl"
    }
    else {
        Write-Host "`nWARNING: This completes a real record in your local EduPay database and may trigger Kafka events." -ForegroundColor Yellow
        $confirm = Read-Host "Type COMPLETE to complete payment $paymentId for order $orderId"

        if ($confirm -eq "COMPLETE") {
            $checkoutUrl = [string]$payment.checkoutUrl
            $completeUrl = $checkoutUrl.TrimEnd('/') + "/complete"

            $completion = Invoke-Check "Complete mock checkout" {
                Invoke-WebRequest `
                    -Method Post `
                    -Uri $completeUrl `
                    -ContentType "application/x-www-form-urlencoded" `
                    -Body @{ status = "SUCCEEDED" } `
                    -ErrorAction Stop
            }

            if ($completion) {
                $paymentSucceeded = Wait-ForCondition {
                    $p = Invoke-Api GET "$BaseUrl/api/v1/payments/$paymentId" $headers
                    if ($p.status -eq "SUCCEEDED") { $p } else { $null }
                }

                if ($paymentSucceeded) {
                    Write-Result "Payment reaches SUCCEEDED" "PASS"
                }
                else {
                    Write-Result "Payment reaches SUCCEEDED" "FAIL" "Timed out waiting for status"
                }

                $paidOrder = Wait-ForCondition {
                    $o = Invoke-Api GET "$BaseUrl/api/v1/orders/$orderId" $headers
                    if ($o.status -eq "PAID") { $o } else { $null }
                }

                if ($paidOrder) {
                    Write-Result "Order reaches PAID" "PASS"
                }
                else {
                    Write-Result "Order reaches PAID" "FAIL" "Check payment event publishing, Kafka, and order consumer"
                }

                # 9. Attempt enrollment only after payment and order state are verified.
                if ($paymentSucceeded -and $paidOrder) {
                    $enrollmentUrl = "$BaseUrl/api/v1/enrollments?courseId=$CourseId&orderId=$orderId&paymentId=$paymentId"

                    $enrollment = Invoke-Check "Create enrollment for paid course" {
                        Invoke-Api POST $enrollmentUrl $headers
                    }

                    if ($enrollment -and $enrollment.id) {
                        $enrollmentId = [long]$enrollment.id
                        Write-Result "Capture enrollment ID" "INFO" "$enrollmentId"

                        $myEnrollments = Invoke-Check "Read my enrollments" {
                            Invoke-Api GET "$BaseUrl/api/v1/enrollments/me" $headers
                        }

                        if ($myEnrollments) {
                            $foundEnrollment = @($myEnrollments | Where-Object {
                                [long]$_.id -eq $enrollmentId -and
                                [long]$_.courseId -eq $CourseId
                            }).Count -gt 0

                            if ($foundEnrollment) {
                                Write-Result "Enrollment appears in my enrollments" "PASS"
                            }
                            else {
                                Write-Result "Enrollment appears in my enrollments" "FAIL"
                            }
                        }

                        Invoke-Check "Read enrollment by ID" {
                            Invoke-Api GET "$BaseUrl/api/v1/enrollments/$enrollmentId" $headers
                        } | Out-Null
                    }
                }
            }
        }
        else {
            Write-Result "Complete mock checkout" "SKIP" "Confirmation text did not match"
        }
    }
}
else {
    Write-Result "Payment completion and enrollment" "SKIP" "Run again with -CompletePayment when ready"
}

# 10. Check notifications. Event-driven notifications may take time to appear.
$notifications = Invoke-Check "Read my notifications" {
    Invoke-Api GET "$BaseUrl/api/v1/notifications/me" $headers
}

if ($notifications) {
    Write-Result "Notification endpoint returned a response" "PASS" "Count: $(@($notifications).Count)"
}
else {
    Write-Result "Notification contents" "SKIP" "Inspect Kafka consumers and notification service if expected events are absent"
}

Write-Host "`n========== FULL-FLOW SUMMARY ==========" -ForegroundColor Cyan
Write-Host "Passed:  $script:Passed" -ForegroundColor Green
Write-Host "Failed:  $script:Failed" -ForegroundColor Red
Write-Host "Skipped: $script:Skipped" -ForegroundColor Yellow
Write-Host "Order ID:      $orderId"
if ($paymentId) { Write-Host "Payment ID:    $paymentId" }
if ($enrollmentId) { Write-Host "Enrollment ID: $enrollmentId" }

if ($script:Failed -gt 0) {
    Write-Host "RESULT: FAIL - inspect the failed step and relevant service logs." -ForegroundColor Red
    exit 1
}

Write-Host "RESULT: No recorded assertion failures. Review any skipped steps before calling this a complete end-to-end pass." -ForegroundColor Cyan
