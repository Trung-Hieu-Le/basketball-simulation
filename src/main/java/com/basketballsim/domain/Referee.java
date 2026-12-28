package com.basketballsim.domain;

import com.basketballsim.engine.MatchContext;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One representative referee per match. Stats are 0..10, 5 = neutral. */
@Entity
@Table(name = "referees")
@Getter
@Setter
@NoArgsConstructor
public class Referee {

    public static final int STAT_MIN = 0;
    public static final int STAT_MAX = 10;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 100)
    @Column(nullable = false, length = 100)
    private String name;

    @Min(STAT_MIN) @Max(STAT_MAX)
    @Column(nullable = false)
    private int strictness = 5;

    @Min(STAT_MIN) @Max(STAT_MAX)
    @Column(nullable = false)
    private int advantage = 5;

    @Min(STAT_MIN) @Max(STAT_MAX)
    @Column(nullable = false)
    private int consistency = 5;

    @Min(STAT_MIN) @Max(STAT_MAX)
    @Column(name = "technical_tendency", nullable = false)
    private int technicalTendency = 5;

    public MatchContext.RefereeStats toStats() {
        return new MatchContext.RefereeStats(strictness, advantage, consistency, technicalTendency);
    }
}
