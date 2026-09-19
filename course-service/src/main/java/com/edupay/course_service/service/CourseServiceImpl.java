package com.edupay.course_service.service;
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
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class CourseServiceImpl implements CourseService {

    private final CourseRepository courseRepository;
    private final UserClient userClient;

    public CourseServiceImpl(
            CourseRepository courseRepository,
            UserClient userClient
    ) {
        this.courseRepository = courseRepository;
        this.userClient = userClient;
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

        return toResponse(
                courseRepository.save(course)
        );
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

        if (hasSearch && status != null) {

            courses = courseRepository
                    .findByStatusAndTitleContainingIgnoreCase(
                            status,
                            search.trim(),
                            pageable
                    );

        } else if (hasSearch) {

            courses = courseRepository
                    .findByTitleContainingIgnoreCase(
                            search.trim(),
                            pageable
                    );

        } else if (status != null) {

            courses = courseRepository
                    .findByStatus(
                            status,
                            pageable
                    );

        } else {

            courses = courseRepository.findAll(pageable);
        }

        return courses.map(this::toResponse);
    }


    @Override
    @CachePut(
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

        return toResponse(
                courseRepository.save(course)
        );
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

        return toResponse(
                courseRepository.save(course)
        );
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

        courseRepository.delete(course);
    }
    private CourseResponse toResponse(Course course) {

        return new CourseResponse(
                course.getId(),
                course.getTitle(),
                course.getDescription(),
                course.getPrice(),
                course.getInstructorId(),
                course.getStatus(),
                course.getCreatedAt(),
                course.getUpdatedAt()
        );
    }
}