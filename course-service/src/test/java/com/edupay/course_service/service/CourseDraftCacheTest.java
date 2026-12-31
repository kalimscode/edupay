package com.edupay.course_service.service;

import com.edupay.course_service.client.UserClient;
import com.edupay.course_service.dto.CourseRequest;
import com.edupay.course_service.dto.UserResponse;
import com.edupay.course_service.entity.Course;
import com.edupay.course_service.entity.CourseStatus;
import com.edupay.course_service.exception.CourseNotFoundException;
import com.edupay.course_service.outbox.OutboxService;
import com.edupay.course_service.repository.CourseRepository;
import com.edupay.course_service.search.CourseSearchService;
import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CourseDraftCacheTest {

    @Configuration
    @EnableCaching
    static class Caching {
        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager("courses");
        }
    }

    @Test
    void updatingADraftDoesNotExposeItThroughTheCache() {
        CourseRepository repository = mock(CourseRepository.class);
        UserClient users = mock(UserClient.class);
        Course draft = new Course();
        ReflectionTestUtils.setField(draft, "id", 1L);
        ReflectionTestUtils.setField(draft, "createdAt", LocalDateTime.now());
        ReflectionTestUtils.setField(draft, "updatedAt", LocalDateTime.now());
        draft.setStatus(CourseStatus.DRAFT);
        draft.setInstructorId(2L);

        when(users.getCurrentUser("token")).thenReturn(
                new UserResponse(2L, "kc", "teacher", "t@example.com", "T", "One", "INSTRUCTOR", null, null));
        when(repository.findByIdAndInstructorId(1L, 2L)).thenReturn(Optional.of(draft));
        when(repository.findById(1L)).thenReturn(Optional.of(draft));
        when(repository.save(any(Course.class))).thenAnswer(call -> call.getArgument(0));

        try (var context = new AnnotationConfigApplicationContext()) {
            context.register(Caching.class);
            context.registerBean(CourseService.class, () -> new CourseServiceImpl(
                    repository, users, mock(CourseSearchService.class), mock(OutboxService.class)));
            context.refresh();
            CourseService service = context.getBean(CourseService.class);

            service.updateCourse(1L, new CourseRequest("Secret", "Not ready", BigDecimal.ONE), "token");

            assertThrows(CourseNotFoundException.class, () -> service.getCourseById(1L));
        }
    }
}
