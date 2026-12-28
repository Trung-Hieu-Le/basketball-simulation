package com.basketballsim.web;

import com.basketballsim.domain.Referee;
import com.basketballsim.domain.ShirtType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Form model for a referee (keeps the entity id out of the request). */
@Getter
@Setter
public class RefereeInput {

    private static final String HEX = "^#[0-9a-fA-F]{6}$";

    @NotBlank
    @Size(max = 100)
    private String name;

    @Pattern(regexp = HEX, message = "Use a hex colour like #000000")
    private String color1 = "#000000";

    @Pattern(regexp = HEX, message = "Use a hex colour like #ffffff")
    private String color2 = "#ffffff";

    @Pattern(regexp = HEX, message = "Use a hex colour like #ffffff")
    private String color3 = "#ffffff";

    @NotNull
    private ShirtType shirtType = ShirtType.SOLID;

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
        in.color1 = r.getColor1();
        in.color2 = r.getColor2();
        in.color3 = r.getColor3();
        in.shirtType = r.getShirtType();
        in.strictness = r.getStrictness();
        in.advantage = r.getAdvantage();
        in.consistency = r.getConsistency();
        in.technicalTendency = r.getTechnicalTendency();
        return in;
    }

    public void applyTo(Referee r) {
        r.setName(name.trim());
        r.setColor1(color1);
        r.setColor2(color2);
        r.setColor3(color3);
        r.setShirtType(shirtType);
        r.setStrictness(strictness);
        r.setAdvantage(advantage);
        r.setConsistency(consistency);
        r.setTechnicalTendency(technicalTendency);
    }
}
