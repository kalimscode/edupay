package com.edupay.course_service.search;

import com.edupay.course_service.entity.Course;
import org.springframework.stereotype.Service;

import java.time.ZoneOffset;
import java.util.List;

@Service
public class CourseSearchService {

    private final CourseSearchRepository repository;

    public CourseSearchService(CourseSearchRepository repository) {
        this.repository = repository;
    }

    public void index(Course course) {

        CourseDocument document = new CourseDocument(
                course.getId(),
                course.getTitle(),
                course.getDescription(),
                course.getPrice(),
                course.getInstructorId(),
                course.getStatus().name(),
                course.getCreatedAt()
                        .atZone(ZoneOffset.UTC)
                        .toInstant(),
                course.getUpdatedAt()
                        .atZone(ZoneOffset.UTC)
                        .toInstant()
        );

        repository.save(document);
    }


    public void delete(Long courseId) {
        repository.deleteById(courseId);
    }

    public List<CourseDocument> search(String query) {
        return repository.findByTitleContaining(query);
    }
}