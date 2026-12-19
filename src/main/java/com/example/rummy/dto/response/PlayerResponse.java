package com.example.rummy.dto.response;

import com.example.rummy.entity.GamePlayer;

public record PlayerResponse(Integer id, String name, boolean isOut, int rejoinCount) {

    public static PlayerResponse from(GamePlayer p) {
        return new PlayerResponse(p.getId(), p.getName(), p.getIsOut(), p.getRejoinCount());
    }
}