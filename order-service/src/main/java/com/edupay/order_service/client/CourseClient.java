package com.edupay.order_service.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

/** Fetches authoritative course data so clients can no longer choose their own price. */
@Component
public class CourseClient {

    private final RestClient restClient;

    public CourseClient(RestClient.Builder builder,
                        @Value("${edupay.course-service.url:http://localhost:8081}") String url) {
        this.restClient = builder.baseUrl(url).build();
    }

    public CourseData getCourse(Long courseId) {
        ApiResponse<CourseData> response = restClient.get()
                .uri("/api/v1/courses/{id}", courseId)
                .retrieve()
                .body(new ParameterizedTypeReference<ApiResponse<CourseData>>() {});
        if (response == null || response.data() == null) {
            throw new IllegalArgumentException("Course not found: " + courseId);
        }
        return response.data();
    }

    public record ApiResponse<T>(boolean success, String message, T data) {}

    public record CourseData(Long id, String title, BigDecimal price, String status) {}
}
