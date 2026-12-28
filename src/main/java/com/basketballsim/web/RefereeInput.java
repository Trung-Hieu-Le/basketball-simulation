package com.basketballsim.web;

import com.basketballsim.domain.Referee;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Form model for a referee (keeps the entity id out of the request). */
@Getter
@Setter
public class RefereeInput {

    @NotBlank
    @Size(max = 100)
    private String name;

    @NotNull @Min(Referee.STAT_MIN) @Max(Referee.STAT_MAX)
    private Integer strictness = 5;

    @NotNull @Min(Referee.STAT_MIN) @Max(Referee.STAT_MAX)
    private Integer advantage = 5;

    @NotNull @Min(Referee.STAT_MIN) @Max(Referee.STAT_MAX)
    private Integer consistency = 5;

    @NotNull @Min(Referee.STAT_MIN) @Max(Referee.STAT_MAX)
    private Integer technicalTendency = 5;

    public static RefereeInput from(Referee r) {
        RefereeInput in = new RefereeInput();
        in.name = r.getName();
        in.strictness = r.getStrictness();
        in.advantage = r.getAdvantage();
        in.consistency = r.getConsistency();
        in.technicalTendency = r.getTechnicalTendency();
        return in;
    }

    public void applyTo(Referee r) {
        r.setName(name.trim());
        r.setStrictness(strictness);
        r.setAdvantage(advantage);
        r.setConsistency(consistency);
        r.setTechnicalTendency(technicalTendency);
    }
}
