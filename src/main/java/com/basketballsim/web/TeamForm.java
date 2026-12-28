package com.basketballsim.web;

import com.basketballsim.domain.ShirtType;
import com.basketballsim.domain.Team;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Form model for creating/editing a team (region is chosen by id, not bound as an entity). */
@Getter
@Setter
public class TeamForm {

    private static final String HEX = "^#[0-9a-fA-F]{6}$";

    @NotBlank
    @Size(max = 100)
    private String name;

    @NotBlank
    @Size(max = 10)
    private String shortName;

    private Long regionId;

    @Pattern(regexp = HEX, message = "Use a hex colour like #1f2937")
    private String color1 = "#1f2937";

    @Pattern(regexp = HEX, message = "Use a hex colour like #f9fafb")
    private String color2 = "#f9fafb";

    @Pattern(regexp = HEX, message = "Use a hex colour like #ffffff")
    private String color3 = "#ffffff";

    @NotNull
    private ShirtType shirtType = ShirtType.GRADIENT;

    @NotNull @Min(Team.STAT_MIN) @Max(Team.STAT_MAX)
    private Integer insideScoring = 50;

    @NotNull @Min(Team.STAT_MIN) @Max(Team.STAT_MAX)
    private Integer outsideShooting = 50;

    @NotNull @Min(Team.STAT_MIN) @Max(Team.STAT_MAX)
    private Integer playmaking = 50;

    @NotNull @Min(Team.STAT_MIN) @Max(Team.STAT_MAX)
    private Integer ballSecurity = 50;

    @NotNull @Min(Team.STAT_MIN) @Max(Team.STAT_MAX)
    private Integer rebounding = 50;

    @NotNull @Min(Team.STAT_MIN) @Max(Team.STAT_MAX)
    private Integer perimeterDefense = 50;

    @NotNull @Min(Team.STAT_MIN) @Max(Team.STAT_MAX)
    private Integer interiorDefense = 50;

    @NotNull @Min(Team.STAT_MIN) @Max(Team.STAT_MAX)
    private Integer discipline = 50;

    public static TeamForm from(Team team) {
        TeamForm f = new TeamForm();
        f.name = team.getName();
        f.shortName = team.getShortName();
        f.regionId = team.getRegion() == null ? null : team.getRegion().getId();
        f.color1 = team.getColor1();
        f.color2 = team.getColor2();
        f.color3 = team.getColor3();
        f.shirtType = team.getShirtType();
        f.insideScoring = team.getInsideScoring();
        f.outsideShooting = team.getOutsideShooting();
        f.playmaking = team.getPlaymaking();
        f.ballSecurity = team.getBallSecurity();
        f.rebounding = team.getRebounding();
        f.perimeterDefense = team.getPerimeterDefense();
        f.interiorDefense = team.getInteriorDefense();
        f.discipline = team.getDiscipline();
        return f;
    }

    public void applyTo(Team team) {
        team.setName(name.trim());
        team.setShortName(shortName.trim());
        team.setColor1(color1);
        team.setColor2(color2);
        team.setColor3(color3);
        team.setShirtType(shirtType);
        team.setInsideScoring(insideScoring);
        team.setOutsideShooting(outsideShooting);
        team.setPlaymaking(playmaking);
        team.setBallSecurity(ballSecurity);
        team.setRebounding(rebounding);
        team.setPerimeterDefense(perimeterDefense);
        team.setInteriorDefense(interiorDefense);
        team.setDiscipline(discipline);
    }
}
