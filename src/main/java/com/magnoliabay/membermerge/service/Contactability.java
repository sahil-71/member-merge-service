package com.magnoliabay.membermerge.service;

import java.util.ArrayList;
import java.util.List;

import com.magnoliabay.membermerge.entity.MemberEntity;
import com.magnoliabay.membermerge.enums.ContactBlocker;
import com.magnoliabay.membermerge.enums.OutreachOutcome;

/** Who may be contacted, in one place so lookup and worklist always agree. */
final class Contactability {

	private Contactability() {
	}

	static List<ContactBlocker> blockers(MemberEntity m) {
		List<ContactBlocker> reasons = new ArrayList<>();
		if (m.getDeceasedDate() != null) {
			reasons.add(ContactBlocker.DECEASED);
		}
		if (m.isOptedOutByOutreach() || Boolean.TRUE.equals(m.getOptedOut())) {
			reasons.add(ContactBlocker.OPTED_OUT);
		}
		else if (m.getOptedOut() == null) {
			reasons.add(ContactBlocker.CONSENT_NOT_RECORDED);
		}
		if (m.getOpenGaps().isEmpty()) {
			reasons.add(ContactBlocker.NO_OPEN_GAPS);
		}
		return reasons;
	}

	static List<String> warnings(MemberEntity m) {
		List<String> warnings = new ArrayList<>();
		if (m.isHeldForReview()) {
			warnings.add("Identity under review: another record with this ID does not match, confirm who this is");
		}
		if (m.getOptedOut() == null && !m.isOptedOutByOutreach()) {
			warnings.add("No consent on file: do not contact until a preference is recorded");
		}
		if (OutreachOutcome.WRONG_NUMBER.value().equals(m.getLastContactOutcome())) {
			warnings.add("Last outcome was a wrong number, check the phone");
		}
		return warnings;
	}
}
