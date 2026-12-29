package com.magnoliabay.membermerge.service;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.magnoliabay.membermerge.dto.AuditResponse;
import com.magnoliabay.membermerge.dto.CareManagerResponse;
import com.magnoliabay.membermerge.dto.MemberPageResponse;
import com.magnoliabay.membermerge.dto.MemberResponse;
import com.magnoliabay.membermerge.entity.MemberEntity;
import com.magnoliabay.membermerge.enums.ContactBlocker;
import com.magnoliabay.membermerge.exception.BadRequestException;
import com.magnoliabay.membermerge.exception.NotFoundException;
import com.magnoliabay.membermerge.repository.AuditRepository;
import com.magnoliabay.membermerge.repository.CareManagerRepository;
import com.magnoliabay.membermerge.repository.MemberRepository;

@Service
@Transactional(readOnly = true)
public class MemberService {

	private static final int MAX_PAGE_SIZE = 100;

	private final MemberRepository members;
	private final CareManagerRepository careManagers;
	private final AuditRepository audit;

	MemberService(MemberRepository members, CareManagerRepository careManagers, AuditRepository audit) {
		this.members = members;
		this.careManagers = careManagers;
		this.audit = audit;
	}

	public MemberResponse byId(String tenant, UUID id) {
		return members.findByTenantIdAndId(tenant, id).map(MemberService::response)
				.orElseThrow(NotFoundException::new);
	}

	public MemberResponse byMemberKey(String tenant, String memberKey) {
		if (memberKey == null || memberKey.isBlank()) {
			throw new BadRequestException("memberKey is required");
		}
		return members.findByTenantIdAndMemberKey(tenant, memberKey.trim()).map(MemberService::response)
				.orElseThrow(NotFoundException::new);
	}

	public MemberPageResponse list(String tenant, UUID careManagerId, int page, int size) {
		checkPage(page, size);
		PageRequest request = PageRequest.of(page, size, Sort.by("lastName", "firstName", "id"));
		Page<MemberEntity> found = careManagerId == null ? members.findByTenantId(tenant, request)
				: members.findByTenantIdAndCareManagerId(tenant, careManagerId, request);
		return new MemberPageResponse(page, size, found.getTotalElements(),
				found.map(MemberService::response).getContent());
	}

	public List<AuditResponse> history(String tenant, UUID id) {
		byId(tenant, id); // 404 for unknown members and other tenants
		return audit.findByTenantIdAndTargetOrderById(tenant, id.toString()).stream()
				.map(a -> new AuditResponse(a.getAction(), a.getActor(), a.getDetail(), a.getAt())).toList();
	}

	public List<CareManagerResponse> careManagers(String tenant) {
		return careManagers.summaries(tenant);
	}

	static void checkPage(int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new BadRequestException("page must be 0 or more and size between 1 and " + MAX_PAGE_SIZE);
		}
	}

	static MemberResponse response(MemberEntity m) {
		var manager = m.getCareManager();
		List<ContactBlocker> blockers = Contactability.blockers(m);
		return new MemberResponse(m.getId(), m.getMemberKey(), m.getFirstName(), m.getLastName(), m.getSex(),
				m.getBirthYear(), m.getPreferredLanguage(), m.getPhone(), manager == null ? null : manager.getId(),
				manager == null ? null : manager.getName(), m.getRiskLevel(), List.copyOf(m.getOpenGaps()),
				m.getLastContactAt(), m.getLastContactOutcome(), blockers.isEmpty(), blockers,
				Contactability.warnings(m));
	}
}
