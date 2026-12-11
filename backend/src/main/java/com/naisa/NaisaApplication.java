package com.naisa;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class NaisaApplication {

	public static void main(String[] args) {
		SpringApplication.run(NaisaApplication.class, args);
	}

}
