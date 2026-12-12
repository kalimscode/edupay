package com.edupay.cart_service.course;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

@Component
public class CourseClient {

    private final RestClient restClient;

    public CourseClient(RestClient.Builder builder,
            @Value("${edupay.course-service.url:http://localhost:8081}") String baseUrl) {
        this.restClient = builder
                .baseUrl(baseUrl)
                .build();
    }

    public CourseData getCourse(
            Long courseId,
            String authorization
    ) {

        ApiResponse<CourseData> response = restClient
                .get()
                .uri("/api/v1/courses/{id}", courseId)
                .header("Authorization", authorization)
                .retrieve()
                .body(
                        new ParameterizedTypeReference<ApiResponse<CourseData>>() {}
                );

        if (response == null || response.data() == null) {
            throw new IllegalStateException(
                    "Course Service returned no course"
            );
        }

        return response.data();
    }

    public record ApiResponse<T>(
            boolean success,
            String message,
            T data
    ) {
    }

    public record CourseData(
            Long id,
            String title,
            String description,
            BigDecimal price,
            Long instructorId,
            String status
    ) {
    }
}