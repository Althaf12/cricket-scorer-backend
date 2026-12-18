package com.eternivity.cricketscorer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableJpaRepositories(basePackages = "com.eternivity.cricketscorer.repository")
@EnableScheduling
public class CricketScorerBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(CricketScorerBackendApplication.class, args);
	}

}