package com.edupay.course_service.event;

import com.edupay.course_service.config.KafkaConfig;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class CourseEventConsumer {

    @KafkaListener(
            topics = KafkaConfig.COURSE_EVENTS,
            groupId = "course-events-debug"
    )
    public void consume(CourseEvent event) {

        System.out.println(
                "Received course event: " + event
        );
    }
}