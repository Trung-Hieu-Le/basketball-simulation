package com.basketballsim.domain;

import com.basketballsim.engine.TeamRatings;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A team has no players: eight team-level ratings (1..100) drive the whole simulation. */
@Entity
@Table(name = "teams")
@Getter
@Setter
@NoArgsConstructor
public class Team {

    public static final int STAT_MIN = 1;
    public static final int STAT_MAX = 100;
    public static final int DEFAULT_ELO = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @ManyToOne
    @JoinColumn(name = "region_id")
    private Region region;

    /** Optional grouping; set from the guild pages, untouched by the team form. */
    @ManyToOne
    @JoinColumn(name = "guild_id")
    private Guild guild;

    @Column(name = "color_1", nullable = false, length = 7)
    private String color1 = "#1f2937";

    @Column(name = "color_2", nullable = false, length = 7)
    private String color2 = "#f9fafb";

    @Column(name = "color_3", nullable = false, length = 7)
    private String color3 = "#ffffff";

    @Enumerated(EnumType.STRING)
    @Column(name = "shirt_type", nullable = false, length = 30)
    private ShirtType shirtType = ShirtType.GRADIENT;

    @Column(name = "inside_scoring", nullable = false)
    private int insideScoring = 50;

    @Column(name = "outside_shooting", nullable = false)
    private int outsideShooting = 50;

    @Column(nullable = false)
    private int playmaking = 50;

    @Column(name = "ball_security", nullable = false)
    private int ballSecurity = 50;

    @Column(nullable = false)
    private int rebounding = 50;

    @Column(name = "perimeter_defense", nullable = false)
    private int perimeterDefense = 50;

    @Column(name = "interior_defense", nullable = false)
    private int interiorDefense = 50;

    @Column(nullable = false)
    private int discipline = 50;

    /** Rating that follows the results; used to deal teams into groups, never by the match engine. */
    @Column(nullable = false)
    private int elo = DEFAULT_ELO;

    /** Soft delete: set = hidden from pickers and new seasons, still shown in history. */
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public TeamRatings toRatings() {
        return new TeamRatings(name, insideScoring, outsideShooting, playmaking, ballSecurity,
                rebounding, perimeterDefense, interiorDefense, discipline);
    }

    /** Average of the eight stats, used to rank teams (e.g. when picking teams for a season). */
    public double overall() {
        return toRatings().overall();
    }
}
