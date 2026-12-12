
package com.edupay.notification_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;

@EnableKafka
@SpringBootApplication
public class NotificationServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(
				NotificationServiceApplication.class,
				args
		);

		System.out.println("========================================");
		System.out.println("EduPay Notification Service started");
		System.out.println("Port: 8087");
		System.out.println("========================================");
	}
}
