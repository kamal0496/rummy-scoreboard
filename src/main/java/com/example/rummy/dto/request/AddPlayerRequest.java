package com.example.rummy.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddPlayerRequest(
        @NotBlank @Size(max = 30) String name
) {}