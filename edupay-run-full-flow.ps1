[CmdletBinding()]
param(
    [string]$BaseUrl = "http://localhost:8080",
    [string]$PaymentBaseUrl = "http://localhost:8085",
    [string]$KeycloakUrl = "http://localhost:8180"
)

$ErrorActionPreference = "Stop"
$results = [System.Collections.Generic.List[object]]::new()
$orderId = $null
$paymentId = $null
$enrollmentId = $null

function Add-Result {
    param([string]$Name, [string]$Status, [string]$Details = "")
    $results.Add([pscustomobject]@{
        Test = $Name
        Result = $Status
        Details = $Details
    })
    $color = "Cyan"
    if ($Status -eq "PASS") { $color = "Green" }
    if ($Status -eq "FAIL") { $color = "Red" }
    if ($Status -eq "SKIP") { $color = "Yellow" }
    Write-Host "[$Status] $Name $Details" -ForegroundColor $color
}

function Get-HttpCode {
    param($ErrorRecord)
    if ($ErrorRecord.Exception.Response) {
        try { return [int]$ErrorRecord.Exception.Response.StatusCode.value__ } catch {}
        try { return [int]$ErrorRecord.Exception.Response.StatusCode } catch {}
    }
    if ($ErrorRecord.ErrorDetails.Message -match '(\b401\b|\b403\b|\b404\b|\b409\b|\b429\b|\b500\b|\b502\b|\b503\b)') {
        return [int]$Matches[1]
    }
    return 0
}

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Url,
        [hashtable]$Headers = @{},
        [object]$Body = $null
    )
    $p = @{
        Method = $Method
        Uri = $Url
        Headers = $Headers
        TimeoutSec = 25
        ErrorAction = "Stop"
    }
    if ($null -ne $Body) {
        $p.ContentType = "application/json"
        $p.Body = ConvertTo-Json -InputObject $Body -Depth 12 -Compress
    }
    return Invoke-RestMethod @p
}

function Wait-Until {
    param([scriptblock]$Check, [int]$Attempts = 20, [int]$DelaySeconds = 2)
    for ($i = 0; $i -lt $Attempts; $i++) {
        try {
            $value = & $Check
            if ($null -ne $value) { return $value }
        } catch {}
        Start-Sleep -Seconds $DelaySeconds
    }
    return $null
}

Write-Host "`n========== EDUPAY END-TO-END TEST ==========" -ForegroundColor Cyan
Write-Host "This script performs read-only checks first."
Write-Host "It will NOT create records unless you type the exact confirmation phrases."
Write-Host "It will NOT complete payment unless you separately type COMPLETE-PAYMENT."

# Refresh token using the function already defined in this PowerShell session.
if (Get-Command Get-EduPayToken -ErrorAction SilentlyContinue) {
    try {
        Get-EduPayToken
        $token = $script:token
    } catch {
        Add-Result "Refresh Keycloak token" "FAIL" $_.Exception.Message
        throw "Token refresh failed. Stop here."
    }
} else {
    $token = $env:EDUPAY_ACCESS_TOKEN
    if ([string]::IsNullOrWhiteSpace($token)) {
        throw "No token found. Define Get-EduPayToken in this PowerShell session, or set EDUPAY_ACCESS_TOKEN."
    }
}

if ([string]::IsNullOrWhiteSpace($token)) {
    throw "Keycloak returned an empty access token."
}
$env:EDUPAY_ACCESS_TOKEN = $token
$headers = @{ Authorization = "Bearer $token"; Accept = "application/json" }

# Decode claims locally for diagnostics only. Actual validation is the authenticated request below.
try {
    $parts = $token.Split('.')
    $payload = $parts[1].Replace('-', '+').Replace('_', '/')
    while (($payload.Length % 4) -ne 0) { $payload += '=' }
    $claims = ([Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($payload)) | ConvertFrom-Json)
    $expiry = [DateTimeOffset]::FromUnixTimeSeconds([long]$claims.exp).LocalDateTime
    Add-Result "Token claims decoded" "PASS" ("issuer={0}; azp={1}; expires={2}" -f $claims.iss, $claims.azp, $expiry)
} catch {
    Add-Result "Token claims decoded" "FAIL" $_.Exception.Message
}

# 1. Health checks
$healthChecks = @(
    @{ Name="Gateway"; Url="http://localhost:8080/actuator/health" },
    @{ Name="Course"; Url="http://localhost:8081/actuator/health" },
    @{ Name="User"; Url="http://localhost:8082/actuator/health" },
    @{ Name="Cart"; Url="http://localhost:8083/actuator/health" },
    @{ Name="Order"; Url="http://localhost:8084/actuator/health" },
    @{ Name="Payment"; Url="http://localhost:8085/actuator/health" },
    @{ Name="Enrollment"; Url="http://localhost:8086/actuator/health" },
    @{ Name="Notification"; Url="http://localhost:8087/actuator/health" }
)
foreach ($item in $healthChecks) {
    try {
        $h = Invoke-RestMethod -Uri $item.Url -TimeoutSec 12
        $ok = ($h.status -eq "UP")
        Add-Result "$($item.Name) health" $(if ($ok) {"PASS"} else {"FAIL"}) "status=$($h.status)"
    } catch {
        Add-Result "$($item.Name) health" "FAIL" $_.Exception.Message
    }
}

# 2. Authenticated read-only preflight
$readChecks = @(
    @{ Name="Current user"; Url="$BaseUrl/api/v1/users/me" },
    @{ Name="Course catalogue"; Url="$BaseUrl/api/v1/courses" },
    @{ Name="Cart"; Url="$BaseUrl/api/v1/cart" },
    @{ Name="Order history"; Url="$BaseUrl/api/v1/orders" },
    @{ Name="My enrollments"; Url="$BaseUrl/api/v1/enrollments/me" },
    @{ Name="My notifications"; Url="$BaseUrl/api/v1/notifications/me" }
)
$readData = @{}
$preflightFailed = $false
foreach ($item in $readChecks) {
    try {
        $data = Invoke-Api "GET" $item.Url $headers
        $readData[$item.Name] = $data
        Add-Result "Authenticated GET: $($item.Name)" "PASS" "HTTP 200"
    } catch {
        $preflightFailed = $true
        Add-Result "Authenticated GET: $($item.Name)" "FAIL" ("HTTP {0}: {1}" -f (Get-HttpCode $_), $_.Exception.Message)
    }
}

# 3. Security boundary checks
try {
    $null = Invoke-Api "GET" "$BaseUrl/api/v1/users/me" @{}
    Add-Result "Unauthenticated profile rejected" "FAIL" "Request unexpectedly succeeded"
} catch {
    $code = Get-HttpCode $_
    Add-Result "Unauthenticated profile rejected" $(if ($code -in @(401,403)) {"PASS"} else {"FAIL"}) "HTTP $code"
}
try {
    $null = Invoke-Api "GET" "$BaseUrl/api/v1/orders/internal/1" $headers
    Add-Result "Gateway blocks internal order route" "FAIL" "Request unexpectedly succeeded"
} catch {
    $code = Get-HttpCode $_
    Add-Result "Gateway blocks internal order route" $(if ($code -in @(403,404)) {"PASS"} else {"FAIL"}) "HTTP $code"
}

if ($preflightFailed) {
    Write-Host "`nPreflight has failures. No write tests will run." -ForegroundColor Yellow
} else {
    Write-Host "`n===== COURSE CATALOGUE =====" -ForegroundColor Cyan
    $catalogue = $readData["Course catalogue"]
    $catalogue | ConvertTo-Json -Depth 8

    Write-Host "`nUse the catalogue above to choose a real course and its listed price."
    $courseIdText = Read-Host "Course ID to use for this test (blank skips all write tests)"
    if ([string]::IsNullOrWhiteSpace($courseIdText)) {
        Add-Result "Checkout/payment/enrollment write flow" "SKIP" "No course selected"
    } else {
        $courseId = 0L
        $parsed = [long]::TryParse($courseIdText, [ref]$courseId)
        if (-not $parsed) { throw "Course ID must be a whole number." }

        $courseTitle = Read-Host "Exact course title as shown in catalogue"
        $priceText = Read-Host "Listed unit price as a decimal number (for example 79.99)"
        $unitPrice = [decimal]0
        $priceParsed = [decimal]::TryParse(
            $priceText,
            [Globalization.NumberStyles]::Number,
            [Globalization.CultureInfo]::InvariantCulture,
            [ref]$unitPrice
        )
        if (-not $priceParsed -or $unitPrice -le 0) { throw "Enter a valid positive price from the catalogue." }
        $currency = Read-Host "Currency code shown by the course/order (press Enter for USD)"
        if ([string]::IsNullOrWhiteSpace($currency)) { $currency = "USD" }

        Write-Host "`nThis next section writes a cart item, a new order, and a new payment."
        Write-Host "It does not reuse or modify any existing order/payment."
        $createConfirm = Read-Host "Type CREATE-TEST-ORDER to proceed"
        if ($createConfirm -ne "CREATE-TEST-ORDER") {
            Add-Result "Create cart/order/payment" "SKIP" "Confirmation not supplied"
        } else {
            # Add course to cart and verify.
            try {
                $null = Invoke-Api "POST" "$BaseUrl/api/v1/cart/items" $headers @{ courseId = $courseId }
                Add-Result "Add selected course to cart" "PASS" "courseId=$courseId"
            } catch {
                Add-Result "Add selected course to cart" "FAIL" ("HTTP {0}: {1}" -f (Get-HttpCode $_), $_.Exception.Message)
                throw "Cart mutation failed; stopping before order creation."
            }

            try {
                $cartNow = Invoke-Api "GET" "$BaseUrl/api/v1/cart" $headers
                $cartItems = @($cartNow.items)
                $foundCartItem = @($cartItems | Where-Object { [long]$_.courseId -eq $courseId }).Count -gt 0
                Add-Result "Verify selected course in cart" $(if ($foundCartItem) {"PASS"} else {"FAIL"}) "courseId=$courseId"
                if (-not $foundCartItem) { throw "Selected course was not found in cart; stopping." }
            } catch {
                Add-Result "Verify selected course in cart" "FAIL" $_.Exception.Message
                throw
            }

            $orderBody = @{
                items = @(
                    @{
                        courseId = $courseId
                        courseTitle = $courseTitle
                        unitPrice = $unitPrice
                        quantity = 1
                    }
                )
            }
            $order = Invoke-Api "POST" "$BaseUrl/api/v1/orders" $headers $orderBody
            if (-not $order.id) { throw "Order response did not contain an ID." }
            $orderId = [long]$order.id
            Add-Result "Create new order" "PASS" "orderId=$orderId; status=$($order.status)"

            $orderRead = Invoke-Api "GET" "$BaseUrl/api/v1/orders/$orderId" $headers
            Add-Result "Read newly created order" $(if ([long]$orderRead.id -eq $orderId) {"PASS"} else {"FAIL"}) "orderId=$orderId; status=$($orderRead.status)"

            $amount = [decimal]$orderRead.totalAmount
            if ($amount -le 0) { throw "Order returned an invalid total amount." }
            $orderCurrency = [string]$orderRead.currency
            if ([string]::IsNullOrWhiteSpace($orderCurrency)) { $orderCurrency = $currency }

            $idemKey = "edupay-e2e-$([guid]::NewGuid().ToString('N'))"
            $paymentHeaders = @{ Authorization = "Bearer $token"; Accept = "application/json"; "Idempotency-Key" = $idemKey }
            $paymentBody = @{ orderId = $orderId; amount = $amount; currency = $orderCurrency }
            $payment = Invoke-Api "POST" "$BaseUrl/api/v1/payments" $paymentHeaders $paymentBody
            if (-not $payment.id) { throw "Payment response did not contain an ID." }
            $paymentId = [long]$payment.id
            Add-Result "Create payment with unique idempotency key" "PASS" "paymentId=$paymentId; status=$($payment.status)"

            $paymentRead = Invoke-Api "GET" "$BaseUrl/api/v1/payments/$paymentId" $headers
            Add-Result "Read newly created payment" $(if ([long]$paymentRead.orderId -eq $orderId) {"PASS"} else {"FAIL"}) "paymentId=$paymentId; orderId=$($paymentRead.orderId)"

            # Repeat same idempotency key/payload; expected to return same payment, not create another.
            $paymentRepeat = Invoke-Api "POST" "$BaseUrl/api/v1/payments" $paymentHeaders $paymentBody
            Add-Result "Payment idempotency repeat" $(if ([long]$paymentRepeat.id -eq $paymentId) {"PASS"} else {"FAIL"}) "first=$paymentId; repeat=$($paymentRepeat.id)"

            Write-Host "`nCreated test records: orderId=$orderId paymentId=$paymentId amount=$amount $orderCurrency" -ForegroundColor Yellow
            Write-Host "Payment checkout URL: $($payment.checkoutUrl)"

            $completeConfirm = Read-Host "To submit mock payment success and emit payment events, type COMPLETE-PAYMENT (anything else skips)"
            if ($completeConfirm -eq "COMPLETE-PAYMENT") {
                if ([string]::IsNullOrWhiteSpace([string]$payment.checkoutUrl)) {
                    Add-Result "Mock payment completion" "FAIL" "Payment response did not contain checkoutUrl"
                } else {
                    $completeUrl = ([string]$payment.checkoutUrl).TrimEnd('/') + "/complete"
                    $null = Invoke-WebRequest -Method POST -Uri $completeUrl -ContentType "application/x-www-form-urlencoded" -Body @{ status = "SUCCEEDED" } -TimeoutSec 25 -ErrorAction Stop
                    Add-Result "Submit mock payment success" "PASS" "POST submitted"
                    $paymentSucceeded = Wait-Until {
                        $p = Invoke-Api "GET" "$BaseUrl/api/v1/payments/$paymentId" $headers
                        if ($p.status -eq "SUCCEEDED") { $p } else { $null }
                    }
                    Add-Result "Payment reaches SUCCEEDED" $(if ($paymentSucceeded) {"PASS"} else {"FAIL"}) "paymentId=$paymentId"

                    $paidOrder = Wait-Until {
                        $o = Invoke-Api "GET" "$BaseUrl/api/v1/orders/$orderId" $headers
                        if ($o.status -eq "PAID") { $o } else { $null }
                    }
                    Add-Result "Order reaches PAID" $(if ($paidOrder) {"PASS"} else {"FAIL"}) "orderId=$orderId"

                    if ($paymentSucceeded -and $paidOrder) {
                        $enrollConfirm = Read-Host "Payment and order are verified. Type CREATE-ENROLLMENT to create enrollment"
                        if ($enrollConfirm -eq "CREATE-ENROLLMENT") {
                            $enrollmentUrl = "$BaseUrl/api/v1/enrollments?courseId=$courseId&orderId=$orderId&paymentId=$paymentId"
                            $enrollment = Invoke-Api "POST" $enrollmentUrl $headers
                            if ($enrollment.id) {
                                $enrollmentId = [long]$enrollment.id
                                Add-Result "Create enrollment" "PASS" "enrollmentId=$enrollmentId"
                                $mine = Invoke-Api "GET" "$BaseUrl/api/v1/enrollments/me" $headers
                                $match = @($mine | Where-Object { [long]$_.id -eq $enrollmentId -and [long]$_.courseId -eq $courseId }).Count -gt 0
                                Add-Result "Verify enrollment in /me" $(if ($match) {"PASS"} else {"FAIL"}) "enrollmentId=$enrollmentId"
                                $one = Invoke-Api "GET" "$BaseUrl/api/v1/enrollments/$enrollmentId" $headers
                                Add-Result "Read enrollment by ID" $(if ([long]$one.id -eq $enrollmentId) {"PASS"} else {"FAIL"}) "enrollmentId=$enrollmentId"
                            } else {
                                Add-Result "Create enrollment" "FAIL" "No enrollment ID returned"
                            }
                        } else {
                            Add-Result "Create enrollment" "SKIP" "Enrollment confirmation not supplied"
                        }
                    } else {
                        Add-Result "Enrollment stage" "SKIP" "Payment/order did not reach expected states"
                    }
                }
            } else {
                Add-Result "Mock payment completion" "SKIP" "Payment left in its initial state"
                Add-Result "Order PAID and enrollment checks" "SKIP" "Payment completion was not approved"
            }
        }
    }
}

# Final read-only notification check
try {
    $notifications = Invoke-Api "GET" "$BaseUrl/api/v1/notifications/me" $headers
    Add-Result "Final notification endpoint" "PASS" "HTTP 200; count=$(@($notifications).Count)"
} catch {
    Add-Result "Final notification endpoint" "FAIL" ("HTTP {0}: {1}" -f (Get-HttpCode $_), $_.Exception.Message)
}

Write-Host "`n========== FINAL RESULTS ==========" -ForegroundColor Cyan
$results | Format-Table -AutoSize -Wrap
$passed = @($results | Where-Object Result -eq "PASS").Count
$failed = @($results | Where-Object Result -eq "FAIL").Count
$skipped = @($results | Where-Object Result -eq "SKIP").Count
Write-Host "Passed=$passed  Failed=$failed  Skipped=$skipped  Total=$($results.Count)"
if ($orderId) { Write-Host "Test order ID: $orderId" }
if ($paymentId) { Write-Host "Test payment ID: $paymentId" }
if ($enrollmentId) { Write-Host "Test enrollment ID: $enrollmentId" }
Write-Host "Note: a passing notification GET confirms the endpoint only; inspect event-specific notification contents separately."
