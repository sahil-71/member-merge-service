package com.magnoliabay.membermerge.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

import tools.jackson.databind.JsonNode;

/** One page of the member export. Records stay raw so one bad record does not reject the whole page. */
public record MemberPageRequest(@JsonProperty("snapshot_date") String snapshotDate, @JsonAlias("records") List<JsonNode> data) {
}
