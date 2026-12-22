package com.example.rummy.service;

import com.example.rummy.dto.request.RoundScoreRequest;
import com.example.rummy.dto.request.SubmitRoundRequest;
import com.example.rummy.dto.response.*;
import com.example.rummy.entity.*;
import com.example.rummy.exception.BusinessRuleException;
import com.example.rummy.exception.ResourceNotFoundException;
import com.example.rummy.projection.PlayerStandingView;
import com.example.rummy.projection.PlayerTotalView;
import com.example.rummy.repository.GamePlayerRepository;
import com.example.rummy.repository.ScoreRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class RoundService {

    private static final Duration DUPLICATE_WINDOW = Duration.ofSeconds(10);

    private final GameService gameService;
    private final GamePlayerRepository playerRepository;
    private final ScoreRepository scoreRepository;

    private record ScoreEntry(Integer playerId, Integer score, RoundStatus status) {}

    // ---------- submit a round ----------

    public ScoreboardResponse submitRound(Integer gameId, SubmitRoundRequest request) {
        Game game = gameService.getGameForUpdate(gameId);   // lock first, read everything else after

        int latestRound = scoreRepository.findLatestRound(gameId);
        if (isDuplicateOfLatestRound(gameId, latestRound, request.scores())) {
            return buildScoreboard(game);   // a retry of the same request: nothing to insert
        }

        if (game.getStatus() != GameStatus.STARTED && game.getStatus() != GameStatus.IN_PROGRESS) {
            throw new BusinessRuleException("Cannot add a round to a " + game.getStatus() + " game");
        }

        List<GamePlayer> active = playerRepository.findByGameIdOrderByIdAsc(gameId).stream()
                .filter(p -> !p.getIsOut())
                .toList();
        if (active.size() < 2) {
            throw new BusinessRuleException("At least 2 active players are required to play a round");
        }

        validateRound(active, request.scores());

        int round = latestRound + 1;
        Map<Integer, GamePlayer> playersById = active.stream()
                .collect(Collectors.toMap(GamePlayer::getId, Function.identity()));

        List<Score> rows = request.scores().stream().map(rs -> {
            Score s = new Score();
            s.setGame(game);
            s.setPlayer(playersById.get(rs.playerId()));
            s.setRound(round);
            s.setScore(rs.score());
            s.setRoundStatus(rs.roundStatus());
            return s;
        }).toList();
        scoreRepository.saveAll(rows);

        if (game.getStatus() == GameStatus.STARTED) {
            game.setStatus(GameStatus.IN_PROGRESS);
        }
        if (game.getMaxPoints() != null) {
            applyElimination(game, active);
        }
        return buildScoreboard(game);
    }

    // ---------- rejoin (Pool Rummy) ----------

    public ScoreboardResponse rejoinPlayer(Integer gameId, Integer playerId) {
        Game game = gameService.getGameForUpdate(gameId);   // lock first
        if (game.getMaxPoints() == null) {
            throw new BusinessRuleException("Rejoin is only available in pool games (maxPoints is set)");
        }
        if (game.getStatus() != GameStatus.IN_PROGRESS) {
            throw new BusinessRuleException("Rejoin is only possible while the game is in progress");
        }
        GamePlayer player = playerRepository.findByIdAndGameId(playerId, gameId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Player " + playerId + " not found in game " + gameId));
        if (!player.getIsOut()) {
            throw new BusinessRuleException("Player is not eliminated");
        }

        long highestActive = playerRepository.findStandingsByGameId(gameId).stream()
                .filter(s -> !s.getIsOut())
                .mapToLong(PlayerStandingView::getTotalScore)
                .max()
                .orElseThrow(() -> new BusinessRuleException("No active players in this game"));
        long rejoinScore = highestActive + 1;
        if (rejoinScore >= game.getMaxPoints()) {
            throw new BusinessRuleException("Rejoin not possible: the rejoin score (" + rejoinScore
                    + ") would reach the elimination limit (" + game.getMaxPoints() + ")");
        }

        // Collapse the player's history into one carry-over row holding the rejoin score
        List<Score> rows = scoreRepository.findByGameIdAndPlayerIdOrderByRoundAsc(gameId, playerId);
        if (rows.isEmpty()) {
            throw new IllegalStateException("Eliminated player has no scores: " + playerId);
        }
        Score carryOver = rows.get(rows.size() - 1);
        carryOver.setScore((int) rejoinScore);
        carryOver.setRoundStatus(RoundStatus.PLAYED);
        scoreRepository.deleteAll(rows.subList(0, rows.size() - 1));

        player.setIsOut(false);
        player.setRejoinCount(player.getRejoinCount() + 1);
        return buildScoreboard(game);
    }

    // ---------- read ----------

    @Transactional(readOnly = true)
    public ScoreboardResponse getScoreboard(Integer gameId) {
        return buildScoreboard(gameService.getGameOrThrow(gameId));
    }

    // ---------- helpers ----------

    /** True if the submitted scores exactly match the latest round, which was saved moments ago. */
    private boolean isDuplicateOfLatestRound(Integer gameId, int latestRound,
                                             List<RoundScoreRequest> submitted) {
        if (latestRound == 0) {
            return false;
        }
        List<Score> latest = scoreRepository.findByGameIdAndRound(gameId, latestRound);

        OffsetDateTime savedAt = latest.stream()
                .map(Score::getCreatedAt)
                .max(Comparator.naturalOrder())
                .orElse(null);
        if (savedAt == null || savedAt.isBefore(OffsetDateTime.now().minus(DUPLICATE_WINDOW))) {
            return false;
        }

        Set<ScoreEntry> existing = latest.stream()
                .map(s -> new ScoreEntry(s.getPlayer().getId(), s.getScore(), s.getRoundStatus()))
                .collect(Collectors.toSet());
        Set<ScoreEntry> incoming = submitted.stream()
                .map(s -> new ScoreEntry(s.playerId(), s.score(), s.roundStatus()))
                .collect(Collectors.toSet());

        return existing.equals(incoming);
    }

    private void validateRound(List<GamePlayer> active, List<RoundScoreRequest> scores) {
        Set<Integer> expected = active.stream().map(GamePlayer::getId).collect(Collectors.toSet());
        Set<Integer> received = scores.stream().map(RoundScoreRequest::playerId).collect(Collectors.toSet());

        if (received.size() != scores.size()) {
            throw new BusinessRuleException("A player appears more than once in the round scores");
        }
        if (!received.equals(expected)) {
            throw new BusinessRuleException(
                    "Scores must be submitted for every active player, and only for them. Expected player ids: "
                            + expected);
        }

        List<RoundScoreRequest> winners = scores.stream()
                .filter(s -> s.roundStatus() == RoundStatus.WINNER)
                .toList();
        if (winners.size() != 1) {
            throw new BusinessRuleException("Exactly one player must be the WINNER of a round");
        }
        if (winners.get(0).score() != 0) {
            throw new BusinessRuleException("The WINNER's score must be 0");
        }
    }

    private void applyElimination(Game game, List<GamePlayer> active) {
        Map<Integer, Long> totals = scoreRepository.findTotalsByGameId(game.getId()).stream()
                .collect(Collectors.toMap(PlayerTotalView::getPlayerId, PlayerTotalView::getTotalScore));

        for (GamePlayer p : active) {
            if (totals.getOrDefault(p.getId(), 0L) >= game.getMaxPoints()) {
                p.setIsOut(true);
            }
        }

        List<GamePlayer> remaining = active.stream().filter(p -> !p.getIsOut()).toList();
        if (remaining.size() == 1) {
            gameService.finishGame(game, remaining.get(0));
        }
    }

    private ScoreboardResponse buildScoreboard(Game game) {
        Integer gameId = game.getId();

        List<PlayerStandingResponse> standings = playerRepository.findStandingsByGameId(gameId).stream()
                .map(PlayerStandingResponse::from)
                .toList();

        Map<Integer, List<ScoreResponse>> byRound = scoreRepository
                .findByGameIdOrderByRoundAscPlayerIdAsc(gameId).stream()
                .map(ScoreResponse::from)
                .collect(Collectors.groupingBy(ScoreResponse::round, TreeMap::new, Collectors.toList()));

        List<RoundResponse> rounds = byRound.entrySet().stream()
                .map(e -> new RoundResponse(e.getKey(), e.getValue()))
                .toList();

        return new ScoreboardResponse(
                gameId, game.getName(), game.getMaxPoints(), game.getStatus(),
                game.getWinner() == null ? null : game.getWinner().getId(),
                scoreRepository.findLatestRound(gameId),
                standings, rounds);
    }

    // ---------- undo the latest round ----------

    public ScoreboardResponse undoRound(Integer gameId, Integer round) {
        Game game = gameService.getGameForUpdate(gameId);   // lock first
        if (game.getStatus() == GameStatus.CANCELLED) {
            throw new BusinessRuleException("Cannot undo a round in a cancelled game");
        }

        int latestRound = scoreRepository.findLatestRound(gameId);
        if (latestRound == 0) {
            throw new BusinessRuleException("There are no rounds to undo");
        }
        if (round != latestRound) {
            throw new BusinessRuleException("Round " + round + " is not the latest round (latest is "
                    + latestRound + "). Refresh and try again.");
        }

        List<Score> latestRows = scoreRepository.findByGameIdAndRound(gameId, latestRound);

        // A rejoin collapses a player's history into one row. If that row is in this round,
        // deleting it would lose the player's score, so this round can't be undone.
        for (Score row : latestRows) {
            GamePlayer player = row.getPlayer();
            boolean hasEarlierRounds = scoreRepository
                    .countByGameIdAndPlayerIdAndRoundLessThan(gameId, player.getId(), latestRound) > 0;
            if (player.getRejoinCount() > 0 && !hasEarlierRounds) {
                throw new BusinessRuleException(
                        player.getName() + " rejoined after this round, so it can't be undone");
            }
        }

        scoreRepository.deleteAll(latestRows);
        restoreEliminations(game);
        reopenAfterUndo(game);
        return buildScoreboard(game);
    }

    /** Recomputes every player's isOut from the totals that remain after a round was deleted. */
    private void restoreEliminations(Game game) {
        if (game.getMaxPoints() == null) {
            return; // Points Rummy: nobody is ever eliminated
        }
        Map<Integer, Long> totals = scoreRepository.findTotalsByGameId(game.getId()).stream()
                .collect(Collectors.toMap(PlayerTotalView::getPlayerId, PlayerTotalView::getTotalScore));

        for (GamePlayer player : playerRepository.findByGameIdOrderByIdAsc(game.getId())) {
            player.setIsOut(totals.getOrDefault(player.getId(), 0L) >= game.getMaxPoints());
        }
    }

    /** Reopens a completed game and sets the status to match the rounds that are left. */
    private void reopenAfterUndo(Game game) {
        if (game.getStatus() == GameStatus.COMPLETED) {
            game.setWinner(null);
            game.setCompletedAt(null); // chk_completed_at: completed_at is only allowed for COMPLETED
        }
        boolean hasRounds = scoreRepository.findLatestRound(game.getId()) > 0;
        game.setStatus(hasRounds ? GameStatus.IN_PROGRESS : GameStatus.STARTED);
    }
}