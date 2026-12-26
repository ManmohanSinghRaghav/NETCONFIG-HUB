package com.netconfighub.configuration;

import com.fasterxml.jackson.databind.JsonNode;

public record ConfigurationDifference(
        String path,
        DifferenceType changeType,
        JsonNode fromValue,
        JsonNode toValue) {
}
