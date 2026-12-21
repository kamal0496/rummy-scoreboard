package com.example.rummy.repository;

import com.example.rummy.entity.Game;
import com.example.rummy.entity.GameStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GameRepository extends JpaRepository<Game, Integer> {

    @EntityGraph(attributePaths = "winner")
    List<Game> findAllByOrderByCreatedAtDesc();

    List<Game> findByStatusInOrderByCreatedAtDesc(Collection<GameStatus> statuses);

    // Loads the game and its players in one query (avoids lazy-loading + N+1)
    @EntityGraph(attributePaths = "players")
    Optional<Game> findWithPlayersById(Integer id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from Game g where g.id = :id")
    Optional<Game> findByIdForUpdate(@Param("id") Integer id);
}