package com.magnoliabay.membermerge.service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.magnoliabay.membermerge.dto.WorklistItemResponse;
import com.magnoliabay.membermerge.dto.WorklistResponse;
import com.magnoliabay.membermerge.entity.MemberEntity;
import com.magnoliabay.membermerge.enums.OutreachOutcome;
import com.magnoliabay.membermerge.enums.RiskLevel;
import com.magnoliabay.membermerge.repository.MemberRepository;

@Service
@Transactional(readOnly = true)
public class WorklistService {

	private final MemberRepository members;

	WorklistService(MemberRepository members) {
		this.members = members;
	}

	public WorklistResponse worklist(String tenant, UUID careManagerId, int page, int size) {
		MemberService.checkPage(page, size);
		PageRequest request = PageRequest.of(page, size);
		Page<MemberEntity> found = members.worklist(tenant, careManagerId, request);
		List<WorklistItemResponse> items = new ArrayList<>();
		long rank = request.getOffset();
		for (MemberEntity member : found) {
			items.add(new WorklistItemResponse(++rank, reasons(member), MemberService.response(member)));
		}
		return new WorklistResponse(page, size, found.getTotalElements(), items);
	}

	/** Listed in the order the sort applies them. */
	static List<String> reasons(MemberEntity m) {
		List<String> reasons = new ArrayList<>();
		if (m.isHeldForReview()) {
			reasons.add("Identity under review");
		}
		reasons.add(RiskLevel.from(m.getRiskLevel()).map(level -> level.value() + " risk")
				.orElse("Risk level not recognised"));
		if (OutreachOutcome.WRONG_NUMBER.value().equals(m.getLastContactOutcome())) {
			reasons.add("Ranked lower within its risk level: last outcome was a wrong number");
		}
		int gaps = m.getOpenGaps().size();
		reasons.add(gaps + (gaps == 1 ? " open gap: " : " open gaps: ") + String.join(", ", m.getOpenGaps()));
		reasons.add(m.getLastContactAt() == null ? "Never contacted"
				: "Last contact " + m.getLastContactAt().toLocalDate());
		return reasons;
	}
}
