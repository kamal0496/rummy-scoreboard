package com.example.rummy.dto.response;

import com.example.rummy.entity.GameStatus;
import java.util.List;

public record ScoreboardResponse(
        Integer gameId,
        String gameName,
        Integer maxPoints,
        GameStatus status,
        Integer winnerId,
        int latestRound,
        List<PlayerStandingResponse> standings,   // sorted by total, lowest first
        List<RoundResponse> rounds                // round-by-round grid
) {}