package com.magnoliabay.membermerge.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.magnoliabay.membermerge.dto.WorklistResponse;
import com.magnoliabay.membermerge.security.ApiKeyFilter;
import com.magnoliabay.membermerge.service.WorklistService;

@RestController
@RequestMapping("/api/v1/worklist")
class WorklistController {

	private final WorklistService worklist;

	WorklistController(WorklistService worklist) {
		this.worklist = worklist;
	}

	@GetMapping
	WorklistResponse worklist(@RequestAttribute(ApiKeyFilter.TENANT) String tenant,
			@RequestParam(required = false) UUID careManagerId, @RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "50") int size) {
		return worklist.worklist(tenant, careManagerId, page, size);
	}
}
