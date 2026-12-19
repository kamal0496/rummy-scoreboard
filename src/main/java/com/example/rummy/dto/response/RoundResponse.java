package com.example.rummy.dto.response;

import java.util.List;

public record RoundResponse(int round, List<ScoreResponse> scores) {}