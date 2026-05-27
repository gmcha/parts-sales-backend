package com.pkm.salesbackend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@EnableJpaAuditing
@SpringBootApplication
public class SalesbackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(SalesbackendApplication.class, args);
	}

}
