package com.example.rummy.dto.response;

import com.example.rummy.entity.Game;
import com.example.rummy.entity.GamePlayer;
import com.example.rummy.entity.GameStatus;
import java.time.OffsetDateTime;

public record GameSummaryResponse(
        Integer id,
        String name,
        Integer maxPoints,
        GameStatus status,
        Integer winnerId,
        String winnerName,
        OffsetDateTime createdAt,
        OffsetDateTime completedAt
) {
    public static GameSummaryResponse from(Game g) {
        GamePlayer winner = g.getWinner();
        return new GameSummaryResponse(
                g.getId(), g.getName(), g.getMaxPoints(), g.getStatus(),
                winner == null ? null : winner.getId(),
                winner == null ? null : winner.getName(),
                g.getCreatedAt(), g.getCompletedAt());
    }
}