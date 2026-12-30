package com.magnoliabay.membermerge.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.magnoliabay.membermerge.dto.HeldRecordResponse;
import com.magnoliabay.membermerge.dto.RejectedRecordResponse;
import com.magnoliabay.membermerge.dto.StatusResponse;
import com.magnoliabay.membermerge.repository.IngestRepository;
import com.magnoliabay.membermerge.repository.MemberRepository;

@Service
public class StatusService {

	private final MemberRepository members;
	private final IngestRepository ingest;

	StatusService(MemberRepository members, IngestRepository ingest) {
		this.members = members;
		this.ingest = ingest;
	}

	@Transactional(readOnly = true)
	public StatusResponse status(String tenant) {
		var c = members.statusCounts(tenant);
		return new StatusResponse(c.getMembers(), c.getContactable(), c.getOptedOut(), c.getDeceased(), c.getClaims(),
				c.getClaimsWithoutMember(), c.getRejectedRecords(), c.getHeldForReview(), c.getOutcomesLogged());
	}

	@Transactional(readOnly = true)
	public List<HeldRecordResponse> heldRecords(String tenant, int page, int size) {
		MemberService.checkPage(page, size);
		return ingest.heldRecords(tenant, size, (long) page * size).stream()
				.map(r -> new HeldRecordResponse(r.getId(), r.getMemberId(), r.getMemberKey(), r.getReason(),
						r.getPayload(), r.getReceivedAt()))
				.toList();
	}

	@Transactional(readOnly = true)
	public List<RejectedRecordResponse> rejected(String tenant, int page, int size) {
		MemberService.checkPage(page, size);
		return ingest.rejected(tenant, size, (long) page * size).stream()
				.map(r -> new RejectedRecordResponse(r.getId(), r.getKind(), r.getReason(), r.getPayload(),
						r.getReceivedAt()))
				.toList();
	}
}
