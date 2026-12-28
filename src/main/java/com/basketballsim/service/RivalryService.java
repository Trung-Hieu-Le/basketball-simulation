package com.basketballsim.service;

import com.basketballsim.domain.Rivalry;
import com.basketballsim.domain.Team;
import com.basketballsim.repo.RivalryRepository;
import com.basketballsim.repo.TeamRepository;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RivalryService {

    private final RivalryRepository rivalries;
    private final TeamRepository teams;

    public RivalryService(RivalryRepository rivalries, TeamRepository teams) {
        this.rivalries = rivalries;
        this.teams = teams;
    }

    /**
     * Creates ({@code id == null}) or updates a rivalry and makes {@code teamIds} exactly its members.
     * Fewer than two distinct existing teams is refused: one team cannot be its own rival.
     */
    @Transactional
    public Rivalry save(Long id, String name, int intensity, String description, Collection<Long> teamIds) {
        if (intensity < Rivalry.INTENSITY_MIN || intensity > Rivalry.INTENSITY_MAX) {
            throw new IllegalArgumentException("Intensity must be " + Rivalry.INTENSITY_MIN + ".."
                    + Rivalry.INTENSITY_MAX);
        }
        Set<Long> wanted = teamIds == null ? Set.of() : new HashSet<>(teamIds);
        List<Team> members = teams.findAllById(wanted);
        if (members.size() < 2) {
            throw new IllegalArgumentException("A rivalry needs at least two teams.");
        }
        Rivalry rivalry = id == null ? new Rivalry()
                : rivalries.findWithTeams(id).orElseThrow(() -> new NoSuchElementException("Rivalry " + id));
        rivalry.setName(name);
        rivalry.setIntensity(intensity);
        rivalry.setDescription(description);
        rivalry.getTeams().clear();
        rivalry.getTeams().addAll(members);
        return rivalries.save(rivalry);
    }

    @Transactional
    public void delete(Long id) {
        rivalries.deleteById(id);
    }
}
