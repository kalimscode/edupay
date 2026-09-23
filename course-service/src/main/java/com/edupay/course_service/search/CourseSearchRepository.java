package com.edupay.course_service.search;

import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;

import java.util.List;

public interface CourseSearchRepository
        extends ElasticsearchRepository<CourseDocument, Long> {

    List<CourseDocument> findByTitleContaining(String title);

    List<CourseDocument> findByStatus(String status);

    List<CourseDocument> findByInstructorId(Long instructorId);
}