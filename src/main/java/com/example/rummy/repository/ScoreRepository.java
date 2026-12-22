package com.example.rummy.repository;

import com.example.rummy.entity.Score;
import com.example.rummy.projection.PlayerTotalView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ScoreRepository extends JpaRepository<Score, Integer> {

    List<Score> findByGameIdOrderByRoundAscPlayerIdAsc(Integer gameId);

    List<Score> findByGameIdAndRound(Integer gameId, Integer round);

    List<Score> findByGameIdAndPlayerIdOrderByRoundAsc(Integer gameId, Integer playerId);

    boolean existsByGameIdAndPlayerIdAndRound(Integer gameId, Integer playerId, Integer round);

    // Latest round number played in a game (0 if none yet)
    @Query("select coalesce(max(s.round), 0) from Score s where s.game.id = :gameId")
    Integer findLatestRound(@Param("gameId") Integer gameId);

    // Running total for one player, used for the elimination check (total >= maxPoints)
    @Query("""
        select coalesce(sum(s.score), 0)
        from Score s
        where s.game.id = :gameId and s.player.id = :playerId
        """)
    Long sumScoreByGameIdAndPlayerId(@Param("gameId") Integer gameId,
                                     @Param("playerId") Integer playerId);

    // Totals for every player that has at least one score
    @Query("""
        select s.player.id as playerId, sum(s.score) as totalScore
        from Score s
        where s.game.id = :gameId
        group by s.player.id
        """)
    List<PlayerTotalView> findTotalsByGameId(@Param("gameId") Integer gameId);

    // Undo a round. clearAutomatically drops stale entities from the persistence context.
    @Modifying(clearAutomatically = true)
    @Query("delete from Score s where s.game.id = :gameId and s.round = :round")
    int deleteByGameIdAndRound(@Param("gameId") Integer gameId, @Param("round") Integer round);

    long countByGameIdAndPlayerIdAndRoundLessThan(Integer gameId, Integer playerId, Integer round);
}