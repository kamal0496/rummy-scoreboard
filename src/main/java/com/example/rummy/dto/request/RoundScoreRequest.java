package com.example.rummy.dto.request;

import com.example.rummy.entity.RoundStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record RoundScoreRequest(
        @NotNull Integer playerId,
        @NotNull @PositiveOrZero Integer score,
        @NotNull RoundStatus roundStatus
) {}