package com.magnoliabay.membermerge.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.magnoliabay.membermerge.dto.AuditResponse;
import com.magnoliabay.membermerge.dto.CareManagerResponse;
import com.magnoliabay.membermerge.dto.MemberPageResponse;
import com.magnoliabay.membermerge.dto.MemberResponse;
import com.magnoliabay.membermerge.dto.MemberSearchRequest;
import com.magnoliabay.membermerge.security.ApiKeyFilter;
import com.magnoliabay.membermerge.service.MemberService;

@RestController
@RequestMapping("/api/v1")
class MemberController {

	private final MemberService members;

	MemberController(MemberService members) {
		this.members = members;
	}

	@GetMapping("/members/{id}")
	MemberResponse byId(@RequestAttribute(ApiKeyFilter.TENANT) String tenant, @PathVariable UUID id) {
		return members.byId(tenant, id);
	}

	@GetMapping("/members/{id}/audit")
	List<AuditResponse> history(@RequestAttribute(ApiKeyFilter.TENANT) String tenant, @PathVariable UUID id) {
		return members.history(tenant, id);
	}

	@PostMapping("/members/search")
	MemberResponse search(@RequestAttribute(ApiKeyFilter.TENANT) String tenant,
			@RequestBody MemberSearchRequest request) {
		return members.byMemberKey(tenant, request.memberKey());
	}

	@GetMapping("/members")
	MemberPageResponse list(@RequestAttribute(ApiKeyFilter.TENANT) String tenant,
			@RequestParam(required = false) UUID careManagerId, @RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "50") int size) {
		return members.list(tenant, careManagerId, page, size);
	}

	@GetMapping("/care-managers")
	List<CareManagerResponse> careManagers(@RequestAttribute(ApiKeyFilter.TENANT) String tenant) {
		return members.careManagers(tenant);
	}
}
