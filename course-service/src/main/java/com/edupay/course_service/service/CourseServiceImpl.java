package com.edupay.course_service.service;

import com.edupay.course_service.dto.CourseRequest;
import com.edupay.course_service.dto.CourseResponse;
import com.edupay.course_service.entity.Course;
import com.edupay.course_service.entity.CourseStatus;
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

    public CourseServiceImpl(CourseRepository courseRepository) {
        this.courseRepository = courseRepository;
    }

    @Override
    public CourseResponse createCourse(CourseRequest request) {

        Course course = new Course();

        course.setTitle(request.title());
        course.setDescription(request.description());
        course.setPrice(request.price());
        course.setInstructorId(request.instructorId());
        course.setStatus(CourseStatus.DRAFT);

        Course savedCourse = courseRepository.save(course);

        return toResponse(savedCourse);
    }

    @Override
    @Transactional(readOnly = true)
    public CourseResponse getCourseById(Long id) {

        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException(id));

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
    public CourseResponse updateCourse(Long id, CourseRequest request) {

        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException(id));

        course.setTitle(request.title());
        course.setDescription(request.description());
        course.setPrice(request.price());
        course.setInstructorId(request.instructorId());

        Course updatedCourse = courseRepository.save(course);

        return toResponse(updatedCourse);
    }

    @Override
    public CourseResponse publishCourse(Long id) {

        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException(id));

        course.setStatus(CourseStatus.PUBLISHED);

        return toResponse(courseRepository.save(course));
    }

    @Override
    public void deleteCourse(Long id) {

        Course course = courseRepository.findById(id)
                .orElseThrow(() -> new CourseNotFoundException(id));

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