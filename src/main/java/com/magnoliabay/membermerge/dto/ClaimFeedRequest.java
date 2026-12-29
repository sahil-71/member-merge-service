package com.magnoliabay.membermerge.dto;

import java.util.List;

import tools.jackson.databind.JsonNode;

/** The claims feed. Records stay raw so one bad claim does not reject the whole feed. */
public record ClaimFeedRequest(List<JsonNode> data) {
}
