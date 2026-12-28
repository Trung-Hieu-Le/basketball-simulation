package com.basketballsim.web;

import com.basketballsim.domain.Rivalry;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/** Form model for a rivalry: its details plus the ids of the teams in it. */
@Getter
@Setter
public class RivalryInput {

    @NotBlank
    @Size(max = 100)
    private String name;

    @NotNull
    @Min(Rivalry.INTENSITY_MIN)
    @Max(Rivalry.INTENSITY_MAX)
    private Integer intensity = 5;

    @Size(max = 255)
    private String description;

    @Size(min = 2, message = "Pick at least two teams")
    private List<Long> teamIds = new ArrayList<>();

    public static RivalryInput from(Rivalry rivalry) {
        RivalryInput in = new RivalryInput();
        in.name = rivalry.getName();
        in.intensity = rivalry.getIntensity();
        in.description = rivalry.getDescription();
        rivalry.getTeams().forEach(t -> in.teamIds.add(t.getId()));
        return in;
    }

    public String trimmedName() {
        return name.trim();
    }

    public String trimmedDescription() {
        return description == null || description.isBlank() ? null : description.trim();
    }
}
