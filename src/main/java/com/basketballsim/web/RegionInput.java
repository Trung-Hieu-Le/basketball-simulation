package com.basketballsim.web;

import com.basketballsim.domain.Region;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Form model for a region (keeps the entity id out of the request). */
@Getter
@Setter
public class RegionInput {

    @NotBlank
    @Size(max = 100)
    private String name;

    @NotBlank
    @Size(max = 10)
    private String shortName;

    @Size(max = 255)
    private String description;

    public static RegionInput from(Region region) {
        RegionInput in = new RegionInput();
        in.name = region.getName();
        in.shortName = region.getShortName();
        in.description = region.getDescription();
        return in;
    }

    public void applyTo(Region region) {
        region.setName(name.trim());
        region.setShortName(shortName.trim());
        region.setDescription(description == null || description.isBlank() ? null : description.trim());
    }
}
