package com.edupay.enrollment_service.controller;

import com.edupay.enrollment_service.client.OrderClient;
import com.edupay.enrollment_service.client.PaymentClient;
import com.edupay.enrollment_service.client.UserClient;
import com.edupay.enrollment_service.dto.EnrollmentResponse;
import com.edupay.enrollment_service.service.EnrollmentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/enrollments")
public class EnrollmentController {
    private final EnrollmentService enrollmentService;
    private final UserClient userClient;
    private final OrderClient orderClient;
    private final PaymentClient paymentClient;

    public EnrollmentController(EnrollmentService enrollmentService, UserClient userClient,
                               OrderClient orderClient, PaymentClient paymentClient) {
        this.enrollmentService = enrollmentService;
        this.userClient = userClient;
        this.orderClient = orderClient;
        this.paymentClient = paymentClient;
    }

    @PostMapping
    public ResponseEntity<EnrollmentResponse> createEnrollment(
            @RequestHeader("Authorization") String authorization,
            @RequestParam Long courseId,
            @RequestParam Long orderId,
            @RequestParam Long paymentId) {
        Long userId = userClient.getCurrentUser(authorization).id();

        // SECURITY: this endpoint used to let ANY logged-in user enroll in ANY course for free.
        // Require a PAID order that belongs to the caller and contains the course.
        var order = orderClient.getOrderInternal(orderId);
        if (order == null
                || !userId.equals(order.userId())
                || !"PAID".equals(order.status())
                || order.items() == null
                || order.items().stream().noneMatch(i -> courseId.equals(i.courseId()))) {
            throw new IllegalArgumentException("No paid order of yours contains this course");
        }

        // Do not trust a caller-supplied paymentId just because the order is paid.
        // Payment Service verifies that the payment belongs to this user.
        var payment = paymentClient.getPayment(paymentId, authorization);
        if (payment == null
                || !paymentId.equals(payment.id())
                || !orderId.equals(payment.orderId())
                || !"SUCCEEDED".equals(payment.status())) {
            throw new IllegalArgumentException("Payment is not a successful payment for this order");
        }
        return ResponseEntity.ok(enrollmentService.createEnrollment(userId, courseId, orderId, paymentId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EnrollmentResponse> getEnrollment(
            @RequestHeader("Authorization") String authorization,
            @PathVariable Long id) {
        Long userId = userClient.getCurrentUser(authorization).id();
        return ResponseEntity.ok(enrollmentService.getEnrollment(userId, id));
    }

    @GetMapping("/me")
    public ResponseEntity<List<EnrollmentResponse>> getMyEnrollments(
            @RequestHeader("Authorization") String authorization) {
        Long userId = userClient.getCurrentUser(authorization).id();
        return ResponseEntity.ok(enrollmentService.getMyEnrollments(userId));
    }
}
