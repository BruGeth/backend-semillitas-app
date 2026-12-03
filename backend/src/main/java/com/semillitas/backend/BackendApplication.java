package com.semillitas.backend;

import com.semillitas.backend.common.RelojLima;
import jakarta.annotation.PostConstruct;
import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BackendApplication {

	@PostConstruct
	void initTimezone() {
		TimeZone.setDefault(TimeZone.getTimeZone(RelojLima.ZONA));
	}

	public static void main(String[] args) {
		TimeZone.setDefault(TimeZone.getTimeZone(RelojLima.ZONA));
		SpringApplication.run(BackendApplication.class, args);
	}

}
