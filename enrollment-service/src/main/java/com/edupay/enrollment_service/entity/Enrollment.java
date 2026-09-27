package com.edupay.enrollment_service.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "enrollments",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_enrollment_user_course",
                        columnNames = {
                                "user_id",
                                "course_id"
                        }
                ),
                @UniqueConstraint(
                        name = "uk_enrollment_order",
                        columnNames = "order_id"
                ),
                @UniqueConstraint(
                        name = "uk_enrollment_payment",
                        columnNames = "payment_id"
                )
        }
)
public class Enrollment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(
            name = "user_id",
            nullable = false
    )
    private Long userId;

    @Column(
            name = "course_id",
            nullable = false
    )
    private Long courseId;

    @Column(
            name = "order_id",
            nullable = false
    )
    private Long orderId;

    @Column(
            name = "payment_id",
            nullable = false
    )
    private Long paymentId;

    @Enumerated(EnumType.STRING)
    @Column(
            nullable = false,
            length = 30
    )
    private EnrollmentStatus status;

    @Column(
            name = "enrolled_at",
            nullable = false
    )
    private LocalDateTime enrolledAt;

    @Column(
            name = "created_at",
            nullable = false
    )
    private LocalDateTime createdAt;

    @Column(
            name = "updated_at",
            nullable = false
    )
    private LocalDateTime updatedAt;

    protected Enrollment() {
    }

    public Enrollment(
            Long userId,
            Long courseId,
            Long orderId,
            Long paymentId
    ) {
        this.userId = userId;
        this.courseId = courseId;
        this.orderId = orderId;
        this.paymentId = paymentId;
        this.status = EnrollmentStatus.ACTIVE;
        this.enrolledAt = LocalDateTime.now();
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getCourseId() {
        return courseId;
    }

    public Long getOrderId() {
        return orderId;
    }

    public Long getPaymentId() {
        return paymentId;
    }

    public EnrollmentStatus getStatus() {
        return status;
    }

    public LocalDateTime getEnrolledAt() {
        return enrolledAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}