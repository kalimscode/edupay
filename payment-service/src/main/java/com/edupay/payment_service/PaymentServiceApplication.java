package com.edupay.payment_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class PaymentServiceApplication {

	public static void main(String[] args) {

		SpringApplication.run(
				PaymentServiceApplication.class,
				args
		);

		System.out.println(
				"========================================"
		);

		System.out.println(
				"EduPay Payment Service started"
		);

		System.out.println(
				"Port: 8085"
		);

		System.out.println(
				"========================================"
		);
	}
}