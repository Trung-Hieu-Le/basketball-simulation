package com.basketballsim.service;

import com.basketballsim.domain.Conference;
import com.basketballsim.domain.Series;
import com.basketballsim.domain.SeriesPhase;
import com.basketballsim.domain.SeriesStage;
import com.basketballsim.domain.Team;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * What the shared {@code court-bracket} fragment draws, for the Playoffs and for the NBA Cup knockout alike:
 * the left half (EAST above WEST), the right half (NORTH above SOUTH), the two cross-conference semifinals, the
 * Finals in the centre and the third-place game under it. Only the {@link Card} content differs (best-of series or
 * single game).
 */
public record BracketView(List<ConferenceTree> left, List<ConferenceTree> right, List<Card> semis,
                          Card finale, Card thirdPlace) {

    /** One conference's tree: rounds from the first round to the conference final. */
    public record ConferenceTree(Conference conference, String name, List<Round> rounds) {
    }

    public record Round(String label, List<Card> cards) {
    }

    /**
     * One series or game. {@code homeTeam}/{@code awayTeam} are the series' slots A and B (null while still waiting).
     *
     * @param score  "4–2" for a best-of series, "98–91" for a single game, empty until played
     * @param status TBD (teams not known), SCHEDULED (ready, not played) or DONE
     * @param previewGameId the played game a hover preview can show (single-game cards only), else null
     */
    public record Card(Long seriesId, Long seasonId, String label, Team homeTeam, Team awayTeam,
                       Integer homeSeed, Integer awaySeed, String score, String status, Long winnerId,
                       Long previewGameId) {

        public boolean isReady() {
            return homeTeam != null && awayTeam != null;
        }

        public boolean isDone() {
            return "DONE".equals(status);
        }

        public boolean homeWon() {
            return winnerId != null && homeTeam != null && winnerId.equals(homeTeam.getId());
        }

        public boolean awayWon() {
            return winnerId != null && awayTeam != null && winnerId.equals(awayTeam.getId());
        }
    }

    /**
     * Builds the view from the series of one phase (PLAYOFFS or CUP; Play-In series are ignored).
     *
     * @param scoreOf text for a played single game / a series score, see {@link Card#score()}
     */
    public static BracketView build(List<Series> all, SeriesPhase phase, Function<Series, String> scoreOf,
                                    Function<Series, Long> previewOf) {
        List<Series> mine = all.stream().filter(s -> s.getPhase() == phase).toList();
        int conferenceRounds = mine.stream().filter(s -> s.getStage() == SeriesStage.CONFERENCE)
                .mapToInt(Series::getRoundNo).max().orElse(0);

        List<ConferenceTree> left = new ArrayList<>();
        List<ConferenceTree> right = new ArrayList<>();
        for (Conference conference : Conference.values()) {
            ConferenceTree tree = tree(mine, conference, conferenceRounds, scoreOf, previewOf);
            (conference.ordinal() < 2 ? left : right).add(tree);
        }
        List<Card> semis = mine.stream().filter(s -> s.getStage() == SeriesStage.SEMI)
                .sorted(Comparator.comparingInt(Series::getSlot))
                .map(s -> card(s, "Semifinal " + s.getSlot(), scoreOf, previewOf)).toList();
        Card finale = mine.stream().filter(s -> s.getStage() == SeriesStage.FINAL).findFirst()
                .map(s -> card(s, "Finals", scoreOf, previewOf)).orElse(null);
        Card third = mine.stream().filter(s -> s.getStage() == SeriesStage.THIRD).findFirst()
                .map(s -> card(s, "Third place", scoreOf, previewOf)).orElse(null);
        return new BracketView(left, right, semis, finale, third);
    }

    private static ConferenceTree tree(List<Series> mine, Conference conference, int conferenceRounds,
                                       Function<Series, String> scoreOf, Function<Series, Long> previewOf) {
        List<Round> rounds = new ArrayList<>();
        for (int round = 1; round <= conferenceRounds; round++) {
            int r = round;
            List<Card> cards = mine.stream()
                    .filter(s -> s.getStage() == SeriesStage.CONFERENCE && s.getConference() == conference
                            && s.getRoundNo() == r)
                    .sorted(Comparator.comparingInt(Series::getSlot))
                    .map(s -> card(s, roundLabel(r, conferenceRounds), scoreOf, previewOf)).toList();
            rounds.add(new Round(roundLabel(round, conferenceRounds), cards));
        }
        return new ConferenceTree(conference, conference.getLabel(), rounds);
    }

    static String roundLabel(int round, int conferenceRounds) {
        if (round == conferenceRounds) {
            return "Conference Finals";
        }
        if (round == conferenceRounds - 1) {
            return "Conference Semifinals";
        }
        return round == 1 ? "First Round" : "Round " + round;
    }

    static Card card(Series s, String label, Function<Series, String> scoreOf,
                             Function<Series, Long> previewOf) {
        String status = !s.isReady() ? "TBD" : (s.isComplete() ? "DONE" : "SCHEDULED");
        String score = s.isReady() ? scoreOf.apply(s) : "";
        return new Card(s.getId(), s.getSeason().getId(), label, s.getTeamA(), s.getTeamB(), s.getSeedA(), s.getSeedB(),
                score == null ? "" : score, status, s.getWinner() == null ? null : s.getWinner().getId(),
                s.isReady() ? previewOf.apply(s) : null);
    }
}
