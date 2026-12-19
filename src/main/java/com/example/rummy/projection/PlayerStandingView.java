package com.example.rummy.projection;

public interface PlayerStandingView {
    Integer getPlayerId();
    String getPlayerName();
    Boolean getIsOut();
    Integer getRejoinCount();
    Long getTotalScore();
}