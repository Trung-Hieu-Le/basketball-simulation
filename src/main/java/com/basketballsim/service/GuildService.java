package com.basketballsim.service;

import com.basketballsim.domain.Guild;
import com.basketballsim.domain.Team;
import com.basketballsim.repo.GuildRepository;
import com.basketballsim.repo.TeamRepository;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GuildService {

    private final GuildRepository guilds;
    private final TeamRepository teams;

    public GuildService(GuildRepository guilds, TeamRepository teams) {
        this.guilds = guilds;
        this.teams = teams;
    }

    /**
     * Saves the guild and makes {@code teamIds} exactly its members: listed teams join (leaving any other guild,
     * since a team has one guild), unlisted current members leave. Unknown ids are ignored.
     */
    @Transactional
    public void save(Guild guild, Collection<Long> teamIds) {
        guilds.save(guild);
        Set<Long> wanted = teamIds == null ? Set.of() : new HashSet<>(teamIds);
        for (Team team : teams.findAllByDeletedAtIsNullOrderByNameAsc()) {
            boolean member = team.getGuild() != null && team.getGuild().getId().equals(guild.getId());
            boolean listed = wanted.contains(team.getId());
            if (listed && !member) {
                team.setGuild(guild);
            } else if (!listed && member) {
                team.setGuild(null);
            }
        }
    }

    /** Members are released first (the FK would also do it) so no stale team stays attached in this session. */
    @Transactional
    public void delete(Long guildId) {
        for (Team team : teams.findAllByDeletedAtIsNullOrderByNameAsc()) {
            if (team.getGuild() != null && team.getGuild().getId().equals(guildId)) {
                team.setGuild(null);
            }
        }
        teams.flush();
        guilds.deleteById(guildId);
    }
}
