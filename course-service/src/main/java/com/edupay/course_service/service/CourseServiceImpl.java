package com.edupay.course_service.service;
import java.time.ZoneOffset;

import com.edupay.course_service.event.CourseEvent;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;
import com.edupay.course_service.outbox.OutboxService;
import com.edupay.course_service.search.CourseSearchService;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import com.edupay.course_service.client.UserClient;
import com.edupay.course_service.dto.CourseRequest;
import com.edupay.course_service.dto.CourseResponse;
import com.edupay.course_service.dto.UserResponse;
import com.edupay.course_service.entity.Course;
import com.edupay.course_service.entity.CourseStatus;
import com.edupay.course_service.exception.CourseAccessDeniedException;
import com.edupay.course_service.exception.CourseNotFoundException;
import com.edupay.course_service.repository.CourseRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Transactional
public class CourseServiceImpl implements CourseService {

    private final CourseRepository courseRepository;
    private final UserClient userClient;
    private final CourseSearchService courseSearchService;
    private final OutboxService outboxService;

    public CourseServiceImpl(CourseRepository courseRepository, UserClient userClient, CourseSearchService courseSearchService,OutboxService outboxService) {
        this.courseRepository = courseRepository;
        this.userClient = userClient;
        this.courseSearchService = courseSearchService;
        this.outboxService = outboxService;
    }
    private UserResponse getCurrentUser(
            String accessToken
    ) {
        return userClient.getCurrentUser(accessToken);
    }

    @Override
    public CourseResponse createCourse(
            CourseRequest request,
            String accessToken
    ) {

        UserResponse user =
                userClient.getCurrentUser(
                        accessToken
                );

        if (!"INSTRUCTOR".equals(user.role())) {
            throw new IllegalStateException(
                    "Only instructors can create courses"
            );
        }

        Course course = new Course();

        course.setTitle(request.title());
        course.setDescription(request.description());
        course.setPrice(request.price());

        // IMPORTANT:
        // instructorId comes from User Service,
        // NOT from the client request.
        course.setInstructorId(user.id());

        course.setStatus(
                CourseStatus.DRAFT
        );
        Course saved = courseRepository.save(course);

        courseSearchService.index(saved);

        CourseEvent event = new CourseEvent(
                UUID.randomUUID().toString(),
                "COURSE_CREATED",
                saved.getId(),
                saved.getTitle(),
                saved.getPrice(),
                saved.getInstructorId(),
                saved.getStatus(),
                LocalDateTime.now()
        );

        outboxService.saveEvent(
                "COURSE",
                String.valueOf(saved.getId()),
                "COURSE_CREATED",
                event
        );

        return toResponse(saved);
    }

    @Override
    @Cacheable(
            value = "courses",
            key = "#id"
    )
    @Transactional(readOnly = true)
    public CourseResponse getCourseById(Long id) {

        Course course = courseRepository.findById(id)
                .orElseThrow(() ->
                        new CourseNotFoundException(id)
                );

        // Public course detail must never expose an unpublished draft.
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            throw new CourseNotFoundException(id);
        }

        return toResponse(course);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CourseResponse> searchCourses(
            String search,
            CourseStatus status,
            Pageable pageable
    ) {

        Page<Course> courses;

        boolean hasSearch =
                search != null && !search.isBlank();

        // The catalog endpoint is public: only PUBLISHED courses are listed.
        // Draft listing is intentionally not exposed by this public endpoint.
        if (status == CourseStatus.DRAFT) {
            throw new CourseAccessDeniedException();
        }

        CourseStatus effectiveStatus =
                status == null ? CourseStatus.PUBLISHED : status;

        if (hasSearch) {
            courses = courseRepository
                    .findByStatusAndTitleContainingIgnoreCase(
                            effectiveStatus,
                            search.trim(),
                            pageable
                    );
        } else {
            courses = courseRepository.findByStatus(
                    effectiveStatus,
                    pageable
            );
        }

        return courses.map(this::toResponse);
    }


    @Override
    @CacheEvict(
            value = "courses",
            key = "#id"
    )
    public CourseResponse updateCourse(
            Long id,
            CourseRequest request,
            String accessToken
    ) {

        UserResponse user =
                getCurrentUser(accessToken);

        Course course =
                courseRepository
                        .findByIdAndInstructorId(
                                id,
                                user.id()
                        )
                        .orElseThrow(
                                CourseAccessDeniedException::new
                        );

        course.setTitle(request.title());
        course.setDescription(request.description());
        course.setPrice(request.price());

        Course saved = courseRepository.save(course);

        courseSearchService.index(saved);

        CourseEvent event = new CourseEvent(
                UUID.randomUUID().toString(),
                "COURSE_UPDATED",
                saved.getId(),
                saved.getTitle(),
                saved.getPrice(),
                saved.getInstructorId(),
                saved.getStatus(),
                LocalDateTime.now()
        );

        outboxService.saveEvent(
                "COURSE",
                String.valueOf(saved.getId()),
                "COURSE_UPDATED",
                event
        );

        return toResponse(saved);
    }
    @Override
    @CachePut(
            value = "courses",
            key = "#id"
    )
    public CourseResponse publishCourse(
            Long id,
            String accessToken
    ) {

        UserResponse user =
                getCurrentUser(accessToken);

        Course course =
                courseRepository
                        .findByIdAndInstructorId(
                                id,
                                user.id()
                        )
                        .orElseThrow(
                                CourseAccessDeniedException::new
                        );

        course.setStatus(
                CourseStatus.PUBLISHED
        );
        Course saved = courseRepository.save(course);

        courseSearchService.index(saved);

        CourseEvent event = new CourseEvent(
                UUID.randomUUID().toString(),
                "COURSE_PUBLISHED",
                saved.getId(),
                saved.getTitle(),
                saved.getPrice(),
                saved.getInstructorId(),
                saved.getStatus(),
                LocalDateTime.now()
        );

        outboxService.saveEvent(
                "COURSE",
                String.valueOf(saved.getId()),
                "COURSE_PUBLISHED",
                event
        );

        return toResponse(saved);
    }
    @Override
    @CacheEvict(
            value = "courses",
            key = "#id"
    )
    public void deleteCourse(
            Long id,
            String accessToken
    ) {
        UserResponse user = getCurrentUser(accessToken);

        Course course = courseRepository
                .findByIdAndInstructorId(
                        id,
                        user.id()
                )
                .orElseThrow(
                        CourseAccessDeniedException::new
                );

        CourseEvent event = new CourseEvent(
                UUID.randomUUID().toString(),
                "COURSE_DELETED",
                course.getId(),
                course.getTitle(),
                course.getPrice(),
                course.getInstructorId(),
                course.getStatus(),
                LocalDateTime.now()
        );

        outboxService.saveEvent(
                "COURSE",
                String.valueOf(course.getId()),
                "COURSE_DELETED",
                event
        );

        courseRepository.delete(course);
        courseSearchService.delete(id);
    }
    @Override
    @Transactional(readOnly = true)
    public List<CourseResponse> searchCourses(String query) {

        return courseSearchService.search(query)
                .stream()
                .filter(document -> "PUBLISHED".equals(document.getStatus()))
                .map(document -> new CourseResponse(
                        document.getId(),
                        document.getTitle(),
                        document.getDescription(),
                        document.getPrice(),
                        document.getInstructorId(),
                        CourseStatus.valueOf(document.getStatus()),
                        document.getCreatedAt()
                                .atZone(ZoneOffset.UTC)
                                .toInstant(),

                        document.getUpdatedAt()
                                .atZone(ZoneOffset.UTC)
                                .toInstant()
                ))
                .toList();
    }

    private CourseResponse toResponse(Course course) {

        return new CourseResponse(
                course.getId(),
                course.getTitle(),
                course.getDescription(),
                course.getPrice(),
                course.getInstructorId(),
                course.getStatus(),
                course.getCreatedAt()
                        .atZone(ZoneOffset.UTC)
                        .toInstant(),
                course.getUpdatedAt()
                        .atZone(ZoneOffset.UTC)
                        .toInstant()
        );
    }
}