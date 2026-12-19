package com.example.rummy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(
        name = "scores",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_game_player_round",
                columnNames = {"game_id", "player_id", "round"}
        )
)
@Getter
@Setter
@NoArgsConstructor
public class Score {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private GamePlayer player;

    @Column(name = "round", nullable = false)
    private Integer round;

    @Column(name = "score", nullable = false)
    private Integer score = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "round_status", nullable = false, length = 20)
    private RoundStatus roundStatus = RoundStatus.PLAYED;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}