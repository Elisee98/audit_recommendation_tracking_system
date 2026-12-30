package com.rra.evidence.dto;

import java.util.List;

public record EvidenceLinkRequest(List<Long> evidenceIds) {
}