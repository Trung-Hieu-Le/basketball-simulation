package com.basketballsim.repo;

import com.basketballsim.domain.SeasonTeam;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeasonTeamRepository extends JpaRepository<SeasonTeam, Long> {

    List<SeasonTeam> findBySeasonIdOrderByConferenceAscDivisionAsc(Long seasonId);
}
