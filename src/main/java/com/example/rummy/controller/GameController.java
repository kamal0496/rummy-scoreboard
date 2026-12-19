package com.example.rummy.controller;

import com.example.rummy.dto.request.AddPlayerRequest;
import com.example.rummy.dto.request.CreateGameRequest;
import com.example.rummy.dto.response.GameResponse;
import com.example.rummy.dto.response.GameSummaryResponse;
import com.example.rummy.dto.response.PlayerResponse;
import com.example.rummy.service.GameService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/games")
@RequiredArgsConstructor
public class GameController {

    private final GameService gameService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GameResponse createGame(@Valid @RequestBody CreateGameRequest request) {
        return gameService.createGame(request);
    }

    @GetMapping
    public List<GameSummaryResponse> listGames() {
        return gameService.listGames();
    }

    @GetMapping("/{gameId}")
    public GameResponse getGame(@PathVariable Integer gameId) {
        return gameService.getGame(gameId);
    }

    @PostMapping("/{gameId}/players")
    @ResponseStatus(HttpStatus.CREATED)
    public PlayerResponse addPlayer(@PathVariable Integer gameId,
                                    @Valid @RequestBody AddPlayerRequest request) {
        return gameService.addPlayer(gameId, request);
    }

    @PostMapping("/{gameId}/complete")
    public GameResponse completeGame(@PathVariable Integer gameId,
                                     @RequestParam(required = false) Integer winnerPlayerId) {
        return gameService.completeGame(gameId, winnerPlayerId);
    }

    @PostMapping("/{gameId}/cancel")
    public GameResponse cancelGame(@PathVariable Integer gameId) {
        return gameService.cancelGame(gameId);
    }
}