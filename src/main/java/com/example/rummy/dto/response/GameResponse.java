package com.example.rummy.dto.response;

import com.example.rummy.entity.Game;
import com.example.rummy.entity.GameStatus;
import java.time.OffsetDateTime;
import java.util.List;

public record GameResponse(
        Integer id,
        String name,
        Integer maxPoints,
        GameStatus status,
        Integer winnerId,
        OffsetDateTime createdAt,
        OffsetDateTime completedAt,
        List<PlayerResponse> players
) {
    public static GameResponse from(Game g) {
        return new GameResponse(
                g.getId(), g.getName(), g.getMaxPoints(), g.getStatus(),
                g.getWinner() == null ? null : g.getWinner().getId(),
                g.getCreatedAt(), g.getCompletedAt(),
                g.getPlayers().stream().map(PlayerResponse::from).toList());
    }
}