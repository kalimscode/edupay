package com.edupay.course_service.exception;

public class CourseAccessDeniedException
        extends RuntimeException {

    public CourseAccessDeniedException() {
        super("You do not have permission to modify this course");
    }
}