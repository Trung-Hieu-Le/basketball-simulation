package com.basketballsim.service;

import com.basketballsim.domain.Referee;
import com.basketballsim.domain.Rivalry;
import com.basketballsim.repo.RivalryRepository;
import com.basketballsim.domain.Team;
import com.basketballsim.engine.MatchContext;
import com.basketballsim.engine.MatchEngine;
import com.basketballsim.engine.MatchResult;
import com.basketballsim.engine.MetaModifiers;
import com.basketballsim.engine.SeasonMeta;
import com.basketballsim.repo.RefereeRepository;
import java.util.List;
import java.util.SplittableRandom;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MatchService {

    /** Result plus the referee that was used (null = neutral, no referee exists). */
    public record Played(MatchResult result, Referee referee, int rivalryIntensity) {
    }

    private final MatchEngine engine = new MatchEngine();
    private final RefereeRepository referees;
    private final RivalryRepository rivalries;

    public MatchService(RefereeRepository referees, RivalryRepository rivalries) {
        this.referees = referees;
        this.rivalries = rivalries;
    }

    /**
     * @param refereeId fixed referee, or null to draw one at random (independent of the teams)
     * @param seed      fixed seed for a repeatable match, or null for a random one
     * @param meta      season meta to play under, or null for none (= BALANCED)
     */
    @Transactional(readOnly = true)
    public Played simulate(Team home, Team away, Long refereeId, Long seed, SeasonMeta meta) {
        long actualSeed = seed != null ? seed : new SplittableRandom().nextLong();
        SplittableRandom draw = new SplittableRandom(actualSeed);

        Referee referee = pickReferee(refereeId, draw);
        // Jitter is always drawn so the seed behaves the same with or without a referee.
        double jitter = draw.nextDouble() * 2 - 1;
        // Rivalry comes from the rivalries as they are now: no random draw, so seeds behave as before.
        int rivalry = rivalries.intensityBetween(home.getId(), away.getId());
        MatchContext context = new MatchContext(
                referee == null ? null : referee.toStats(), referee == null ? 0.0 : jitter, MetaModifiers.of(meta),
                rivalry / (double) Rivalry.INTENSITY_MAX);

        MatchResult result = engine.simulate(home.toRatings(), away.toRatings(), context, draw.nextLong());
        return new Played(result, referee, rivalry);
    }

    /** A replayed match with everything a detail or preview fragment prints. */
    public record Detail(MatchResult result, Referee referee, int rivalryIntensity, Team home, Team away,
                         SeasonMeta meta) {
    }

    /**
     * Replays a stored game from its seed and referee (deterministic) so quarter scores and the box score need no
     * storage. Returns null when the replay no longer equals the stored score (ratings, referee or rivalry were edited
     * after the game), because showing a different match than the one that was played would be wrong.
     */
    @Transactional(readOnly = true)
    public Detail replay(Team home, Team away, Referee referee, long seed, SeasonMeta meta,
                         int homeScore, int awayScore, int overtimes) {
        Played played = simulate(home, away, referee.getId(), seed, meta);
        MatchResult r = played.result();
        if (r.getHomeScore() != homeScore || r.getAwayScore() != awayScore || r.getOvertimes() != overtimes) {
            return null;
        }
        return new Detail(r, played.referee(), played.rivalryIntensity(), home, away, meta);
    }

    private Referee pickReferee(Long refereeId, SplittableRandom draw) {
        if (refereeId != null) {
            return referees.findById(refereeId).orElse(null);
        }
        List<Referee> all = referees.findAllByDeletedAtIsNullOrderByNameAsc();
        return all.isEmpty() ? null : all.get(draw.nextInt(all.size()));
    }
}
