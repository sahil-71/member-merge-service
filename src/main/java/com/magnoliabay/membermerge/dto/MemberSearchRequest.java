package com.magnoliabay.membermerge.dto;

/** Sent in the body so the member key never appears in a URL or access log. */
public record MemberSearchRequest(String memberKey) {
}
