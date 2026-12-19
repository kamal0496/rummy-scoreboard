package com.example.rummy.repository;

import com.example.rummy.entity.Game;
import com.example.rummy.entity.GameStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface GameRepository extends JpaRepository<Game, Integer> {

    List<Game> findAllByOrderByCreatedAtDesc();

    List<Game> findByStatusInOrderByCreatedAtDesc(Collection<GameStatus> statuses);

    // Loads the game and its players in one query (avoids lazy-loading + N+1)
    @EntityGraph(attributePaths = "players")
    Optional<Game> findWithPlayersById(Integer id);
}