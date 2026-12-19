package com.example.rummy.dto.response;

import com.example.rummy.entity.RoundStatus;
import com.example.rummy.entity.Score;

public record ScoreResponse(Integer round, Integer playerId, Integer score, RoundStatus roundStatus) {

    public static ScoreResponse from(Score s) {
        return new ScoreResponse(s.getRound(), s.getPlayer().getId(), s.getScore(), s.getRoundStatus());
    }
}