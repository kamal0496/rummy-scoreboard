package com.example.rummy.dto.response;

import com.example.rummy.entity.Game;
import com.example.rummy.entity.GameStatus;
import java.time.OffsetDateTime;

// Used for the games list: no players, so listing doesn't trigger N+1 queries
public record GameSummaryResponse(
        Integer id,
        String name,
        Integer maxPoints,
        GameStatus status,
        Integer winnerId,
        OffsetDateTime createdAt,
        OffsetDateTime completedAt
) {
    public static GameSummaryResponse from(Game g) {
        return new GameSummaryResponse(
                g.getId(), g.getName(), g.getMaxPoints(), g.getStatus(),
                g.getWinner() == null ? null : g.getWinner().getId(),
                g.getCreatedAt(), g.getCompletedAt());
    }
}