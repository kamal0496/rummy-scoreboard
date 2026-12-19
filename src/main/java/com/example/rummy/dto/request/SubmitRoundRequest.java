package com.example.rummy.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record SubmitRoundRequest(
        @NotEmpty @Valid List<RoundScoreRequest> scores
) {}