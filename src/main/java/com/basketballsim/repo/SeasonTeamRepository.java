package com.basketballsim.repo;

import com.basketballsim.domain.SeasonTeam;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeasonTeamRepository extends JpaRepository<SeasonTeam, Long> {

    List<SeasonTeam> findBySeasonId(Long seasonId);

    /**
     * Teams of a season in group order EAST, WEST, NORTH, SOUTH (enum order, not the alphabetical order the
     * database would give for the stored name), then division. Sorted here because the column is a string.
     */
    default List<SeasonTeam> findBySeasonIdOrderByConferenceAscDivisionAsc(Long seasonId) {
        List<SeasonTeam> rows = new ArrayList<>(findBySeasonId(seasonId));
        rows.sort(Comparator.comparing(SeasonTeam::getConference).thenComparingInt(SeasonTeam::getDivision)
                .thenComparing(st -> st.getTeam().getName()));
        return rows;
    }
}
