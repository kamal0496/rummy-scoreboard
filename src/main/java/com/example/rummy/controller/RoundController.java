package com.example.rummy.controller;

import com.example.rummy.dto.request.SubmitRoundRequest;
import com.example.rummy.dto.response.ScoreboardResponse;
import com.example.rummy.service.RoundService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/games/{gameId}")
@RequiredArgsConstructor
public class RoundController {

    private final RoundService roundService;

    @PostMapping("/rounds")
    @ResponseStatus(HttpStatus.CREATED)
    public ScoreboardResponse submitRound(@PathVariable Integer gameId,
                                          @Valid @RequestBody SubmitRoundRequest request) {
        return roundService.submitRound(gameId, request);
    }

    @GetMapping("/scoreboard")
    public ScoreboardResponse getScoreboard(@PathVariable Integer gameId) {
        return roundService.getScoreboard(gameId);
    }

    @PostMapping("/players/{playerId}/rejoin")
    public ScoreboardResponse rejoinPlayer(@PathVariable Integer gameId,
                                           @PathVariable Integer playerId) {
        return roundService.rejoinPlayer(gameId, playerId);
    }

    @DeleteMapping("/rounds/{round}")
    public ScoreboardResponse undoRound(@PathVariable Integer gameId,
                                        @PathVariable Integer round) {
        return roundService.undoRound(gameId, round);
    }
}