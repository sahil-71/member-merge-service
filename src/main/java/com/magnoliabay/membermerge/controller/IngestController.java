package com.magnoliabay.membermerge.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.magnoliabay.membermerge.dto.ClaimFeedRequest;
import com.magnoliabay.membermerge.dto.IngestResponse;
import com.magnoliabay.membermerge.dto.MemberPageRequest;
import com.magnoliabay.membermerge.security.ApiKeyFilter;
import com.magnoliabay.membermerge.service.IngestService;

@RestController
@RequestMapping("/api/v1/ingest")
class IngestController {

	private final IngestService ingest;

	IngestController(IngestService ingest) {
		this.ingest = ingest;
	}

	@PostMapping("/members")
	IngestResponse members(@RequestAttribute(ApiKeyFilter.TENANT) String tenant, @RequestBody MemberPageRequest request) {
		return ingest.ingestMembers(tenant, request);
	}

	@PostMapping("/claims")
	IngestResponse claims(@RequestAttribute(ApiKeyFilter.TENANT) String tenant, @RequestBody ClaimFeedRequest request) {
		return ingest.ingestClaims(tenant, request);
	}
}
