package com.example.rummy.service;

import com.example.rummy.dto.request.AddPlayerRequest;
import com.example.rummy.dto.request.CreateGameRequest;
import com.example.rummy.dto.response.GameResponse;
import com.example.rummy.dto.response.GameSummaryResponse;
import com.example.rummy.dto.response.PlayerResponse;
import com.example.rummy.entity.Game;
import com.example.rummy.entity.GamePlayer;
import com.example.rummy.entity.GameStatus;
import com.example.rummy.exception.BusinessRuleException;
import com.example.rummy.exception.ResourceNotFoundException;
import com.example.rummy.projection.PlayerStandingView;
import com.example.rummy.repository.GamePlayerRepository;
import com.example.rummy.repository.GameRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class GameService {

    private final GameRepository gameRepository;
    private final GamePlayerRepository playerRepository;

    // ---------- create / read ----------

    public GameResponse createGame(CreateGameRequest request) {
        Game game = new Game();
        game.setName(request.name().trim());
        game.setMaxPoints(request.maxPoints());

        if (request.playerNames() != null) {
            Set<String> seen = new HashSet<>();
            for (String name : request.playerNames()) {
                String trimmed = name.trim();
                if (!seen.add(trimmed)) {
                    throw new BusinessRuleException("Duplicate player name: " + trimmed);
                }
                game.addPlayer(newPlayer(trimmed));
            }
        }
        return GameResponse.from(gameRepository.save(game));   // cascades to players
    }

    @Transactional(readOnly = true)
    public GameResponse getGame(Integer gameId) {
        Game game = gameRepository.findWithPlayersById(gameId)
                .orElseThrow(() -> new ResourceNotFoundException("Game not found: " + gameId));
        return GameResponse.from(game);
    }

    /** Loads the game and locks its row until this transaction ends. Use for every method that changes a game. */
    public Game getGameForUpdate(Integer gameId) {
        return gameRepository.findByIdForUpdate(gameId)
                .orElseThrow(() -> new ResourceNotFoundException("Game not found: " + gameId));
    }

    @Transactional(readOnly = true)
    public List<GameSummaryResponse> listGames() {
        return gameRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(GameSummaryResponse::from)
                .toList();
    }

    // ---------- players ----------

    public PlayerResponse addPlayer(Integer gameId, AddPlayerRequest request) {
        Game game = getGameForUpdate(gameId);
        if (game.getStatus() != GameStatus.STARTED) {
            throw new BusinessRuleException("Players can only be added before the first round");
        }
        String name = request.name().trim();
        if (playerRepository.existsByGameIdAndName(gameId, name)) {
            throw new BusinessRuleException("Player already exists in this game: " + name);
        }
        GamePlayer player = newPlayer(name);
        game.addPlayer(player);
        return PlayerResponse.from(playerRepository.save(player));
    }

    // ---------- finishing ----------

    /** winnerPlayerId is optional: when null, the lowest total among active players wins. */
    public GameResponse completeGame(Integer gameId, Integer winnerPlayerId) {
        Game game = getGameForUpdate(gameId);
        if (game.getStatus() != GameStatus.IN_PROGRESS) {
            throw new BusinessRuleException(
                    "Only an in-progress game can be completed (current status: " + game.getStatus() + ")");
        }
        finishGame(game, resolveWinner(game, winnerPlayerId));
        return GameResponse.from(game);
    }

    public GameResponse cancelGame(Integer gameId) {
        Game game = getGameForUpdate(gameId);
        if (game.getStatus() == GameStatus.COMPLETED || game.getStatus() == GameStatus.CANCELLED) {
            throw new BusinessRuleException("Game is already " + game.getStatus());
        }
        game.setStatus(GameStatus.CANCELLED);
        return GameResponse.from(game);
    }

    // ---------- shared with RoundService ----------

    public Game getGameOrThrow(Integer gameId) {
        return gameRepository.findById(gameId)
                .orElseThrow(() -> new ResourceNotFoundException("Game not found: " + gameId));
    }

    /** Sets winner + COMPLETED + completedAt together, which the chk_completed_at constraint requires. */
    public void finishGame(Game game, GamePlayer winner) {
        game.setWinner(winner);
        game.setStatus(GameStatus.COMPLETED);
        game.setCompletedAt(OffsetDateTime.now());
    }

    // ---------- helpers ----------

    private GamePlayer newPlayer(String name) {
        GamePlayer player = new GamePlayer();
        player.setName(name);
        return player;
    }

    private GamePlayer resolveWinner(Game game, Integer winnerPlayerId) {
        if (winnerPlayerId != null) {
            GamePlayer player = playerRepository.findByIdAndGameId(winnerPlayerId, game.getId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Player " + winnerPlayerId + " not found in game " + game.getId()));
            if (player.getIsOut()) {
                throw new BusinessRuleException("An eliminated player cannot be the winner");
            }
            return player;
        }

        // Standings come back sorted by total (lowest first)
        List<PlayerStandingView> active = playerRepository.findStandingsByGameId(game.getId()).stream()
                .filter(s -> !s.getIsOut())
                .toList();
        if (active.isEmpty()) {
            throw new BusinessRuleException("No active players to pick a winner from");
        }
        if (active.size() > 1 && active.get(0).getTotalScore().equals(active.get(1).getTotalScore())) {
            throw new BusinessRuleException("Tie for the lowest score; specify winnerPlayerId explicitly");
        }
        return playerRepository.findById(active.get(0).getPlayerId())
                .orElseThrow(() -> new ResourceNotFoundException("Player not found"));
    }
}