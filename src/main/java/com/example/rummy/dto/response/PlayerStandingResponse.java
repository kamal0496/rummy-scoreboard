package com.example.rummy.dto.response;

import com.example.rummy.projection.PlayerStandingView;

public record PlayerStandingResponse(
        Integer playerId, String playerName, boolean isOut, int rejoinCount, long totalScore
) {
    public static PlayerStandingResponse from(PlayerStandingView v) {
        return new PlayerStandingResponse(
                v.getPlayerId(), v.getPlayerName(), v.getIsOut(), v.getRejoinCount(), v.getTotalScore());
    }
}