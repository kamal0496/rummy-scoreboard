package com.example.rummy.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateGameRequest(
        @NotBlank @Size(max = 30) String name,
        @Positive Integer maxPoints,                       // null = Points Rummy
        List<@NotBlank @Size(max = 30) String> playerNames // optional, can add later
) {}