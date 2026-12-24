package com.netconfighub.configuration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ConfigurationChangeRequest(
        @Size(max = 1000) String description,
        @NotBlank String configurationContent,
        @NotNull ConfigurationFormat configurationFormat,
        @Size(max = 1000) String changeDescription) {
}
