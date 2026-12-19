package com.example.rummy.repository;

import com.example.rummy.entity.GamePlayer;
import com.example.rummy.projection.PlayerStandingView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface GamePlayerRepository extends JpaRepository<GamePlayer, Integer> {

    List<GamePlayer> findByGameIdOrderByIdAsc(Integer gameId);

    // Also guards against a player id that belongs to a different game
    Optional<GamePlayer> findByIdAndGameId(Integer id, Integer gameId);

    List<GamePlayer> findByGameIdAndIsOutFalse(Integer gameId);

    long countByGameIdAndIsOutFalse(Integer gameId);

    boolean existsByGameIdAndName(Integer gameId, String name);

    // Scoreboard: lowest total first (in Rummy, lower is better).
    // LEFT JOIN keeps players who haven't been scored yet, with total 0.
    @Query("""
        select p.id as playerId,
               p.name as playerName,
               p.isOut as isOut,
               p.rejoinCount as rejoinCount,
               coalesce(sum(s.score), 0) as totalScore
        from GamePlayer p
        left join Score s on s.player = p
        where p.game.id = :gameId
        group by p.id, p.name, p.isOut, p.rejoinCount
        order by coalesce(sum(s.score), 0) asc, p.id asc
        """)
    List<PlayerStandingView> findStandingsByGameId(@Param("gameId") Integer gameId);
}