package com.magnoliabay.membermerge.service;

import java.util.ArrayList;
import java.util.List;

import com.magnoliabay.membermerge.entity.MemberEntity;

/** Who may be contacted, in one place so lookup and worklist always agree. */
final class Contactability {

	private Contactability() {
	}

	static List<String> blockers(MemberEntity m) {
		List<String> reasons = new ArrayList<>();
		if (m.getDeceasedDate() != null) {
			reasons.add("DECEASED");
		}
		if (Boolean.TRUE.equals(m.getOptedOut())) {
			reasons.add("OPTED_OUT");
		}
		if (m.getOpenGaps().isEmpty()) {
			reasons.add("NO_OPEN_GAPS");
		}
		return reasons;
	}

	static List<String> warnings(MemberEntity m) {
		List<String> warnings = new ArrayList<>();
		if (m.getOptedOut() == null) {
			warnings.add("No opt-out recorded, confirm preference on contact");
		}
		if ("wrong_number".equals(m.getLastContactOutcome())) {
			warnings.add("Last outcome was a wrong number, check the phone");
		}
		return warnings;
	}
}
