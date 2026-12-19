package com.example.rummy.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "game_players",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_game_player_name", columnNames = {"game_id", "name"}),
                @UniqueConstraint(name = "uq_player_id_game_id", columnNames = {"id", "game_id"})
        }
)
@Getter
@Setter
@NoArgsConstructor
public class GamePlayer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    @Column(name = "name", nullable = false, length = 30)
    private String name;

    @Column(name = "is_out", nullable = false)
    private Boolean isOut = false;

    // Times the player rejoined after elimination (Pool Rummy)
    @Column(name = "rejoin_count", nullable = false)
    private Integer rejoinCount = 0;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @OneToMany(mappedBy = "player", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Score> scores = new ArrayList<>();
}