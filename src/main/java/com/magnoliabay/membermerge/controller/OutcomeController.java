package com.magnoliabay.membermerge.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.magnoliabay.membermerge.dto.OutcomeRequest;
import com.magnoliabay.membermerge.dto.OutcomeResponse;
import com.magnoliabay.membermerge.security.ApiKeyFilter;
import com.magnoliabay.membermerge.service.OutcomeService;

@RestController
@RequestMapping("/api/v1/members/{id}/outcomes")
class OutcomeController {

	private final OutcomeService outcomes;

	OutcomeController(OutcomeService outcomes) {
		this.outcomes = outcomes;
	}

	@PostMapping
	ResponseEntity<OutcomeResponse> record(@RequestAttribute(ApiKeyFilter.TENANT) String tenant,
			@PathVariable UUID id, @RequestHeader("Idempotency-Key") String idempotencyKey,
			@RequestBody OutcomeRequest request) {
		OutcomeResponse response = outcomes.record(tenant, id, idempotencyKey, request);
		return ResponseEntity.status(response.duplicate() ? HttpStatus.OK : HttpStatus.CREATED).body(response);
	}
}
