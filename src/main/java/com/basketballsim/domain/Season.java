package com.basketballsim.domain;

import com.basketballsim.engine.SeasonMeta;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "seasons")
@Getter
@Setter
@NoArgsConstructor
public class Season {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "season_number", nullable = false)
    private int seasonNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SeasonType type = SeasonType.LEAGUE;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "team_count", nullable = false)
    private int teamCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private SeasonMeta meta = SeasonMeta.BALANCED;

    @Enumerated(EnumType.STRING)
    @Column(name = "cup_status", nullable = false, length = 12)
    private CupStatus cupStatus = CupStatus.NOT_STARTED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SeasonStatus status = SeasonStatus.SETUP;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
