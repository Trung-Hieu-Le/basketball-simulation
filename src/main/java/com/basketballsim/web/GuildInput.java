package com.basketballsim.web;

import com.basketballsim.domain.Guild;
import com.basketballsim.domain.Team;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/** Form model for a guild: its details plus the ids of the member teams. */
@Getter
@Setter
public class GuildInput {

    @NotBlank
    @Size(max = 100)
    private String name;

    @NotBlank
    @Size(max = 10)
    private String shortName;

    @Size(max = 255)
    private String description;

    private List<Long> teamIds = new ArrayList<>();

    public static GuildInput from(Guild guild, List<Team> members) {
        GuildInput in = new GuildInput();
        in.name = guild.getName();
        in.shortName = guild.getShortName();
        in.description = guild.getDescription();
        for (Team t : members) {
            in.teamIds.add(t.getId());
        }
        return in;
    }

    public void applyTo(Guild guild) {
        guild.setName(name.trim());
        guild.setShortName(shortName.trim());
        guild.setDescription(description == null || description.isBlank() ? null : description.trim());
    }
}
