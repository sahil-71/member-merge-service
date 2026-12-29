package com.magnoliabay.membermerge.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.magnoliabay.membermerge.dto.StatusResponse;
import com.magnoliabay.membermerge.repository.MemberRepository;

@Service
public class StatusService {

	private final MemberRepository members;

	StatusService(MemberRepository members) {
		this.members = members;
	}

	@Transactional(readOnly = true)
	public StatusResponse status(String tenant) {
		var c = members.statusCounts(tenant);
		return new StatusResponse(c.getMembers(), c.getContactable(), c.getOptedOut(), c.getDeceased(), c.getClaims(),
				c.getClaimsWithoutMember(), c.getRejectedRecords(), c.getHeldForReview(), c.getOutcomesLogged());
	}
}
