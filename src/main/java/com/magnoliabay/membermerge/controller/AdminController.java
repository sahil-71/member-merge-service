package com.magnoliabay.membermerge.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.magnoliabay.membermerge.dto.StatusResponse;
import com.magnoliabay.membermerge.security.ApiKeyFilter;
import com.magnoliabay.membermerge.service.StatusService;

@RestController
@RequestMapping("/api/v1/admin")
class AdminController {

	private final StatusService status;

	AdminController(StatusService status) {
		this.status = status;
	}

	@GetMapping("/status")
	StatusResponse status(@RequestAttribute(ApiKeyFilter.TENANT) String tenant) {
		return status.status(tenant);
	}
}
