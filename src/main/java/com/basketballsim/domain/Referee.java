package com.basketballsim.domain;

import com.basketballsim.engine.MatchContext;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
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

    @Column(name = "color_1", nullable = false, length = 7)
    private String color1 = "#000000";

    @Column(name = "color_2", nullable = false, length = 7)
    private String color2 = "#ffffff";

    @Column(name = "color_3", nullable = false, length = 7)
    private String color3 = "#ffffff";

    @Enumerated(EnumType.STRING)
    @Column(name = "shirt_type", nullable = false, length = 30)
    private ShirtType shirtType = ShirtType.SOLID;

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

    /** Soft delete: set = hidden from the random-referee pool and pickers, still shown in history. */
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public MatchContext.RefereeStats toStats() {
        return new MatchContext.RefereeStats(strictness, advantage, consistency, technicalTendency);
    }
}
