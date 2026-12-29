package com.magnoliabay.membermerge;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class MemberMergeServiceApplication {

	public static void main(String[] args) {
		// Run in UTC: timestamps are stored in UTC, and Postgres rejects some legacy OS zone names.
		TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
		SpringApplication.run(MemberMergeServiceApplication.class, args);
	}

}
