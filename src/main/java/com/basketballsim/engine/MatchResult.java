package com.basketballsim.engine;

import java.util.List;
import lombok.Getter;

/** Outcome of one simulated match. Quarter lists hold points per period (4 quarters, then each overtime). */
@Getter
public final class MatchResult {

    private final String homeName;
    private final String awayName;
    private final TeamBox homeBox;
    private final TeamBox awayBox;
    private final List<Integer> homeQuarters;
    private final List<Integer> awayQuarters;
    private final int overtimes;
    private final long seed;

    MatchResult(String homeName, String awayName, TeamBox homeBox, TeamBox awayBox,
                List<Integer> homeQuarters, List<Integer> awayQuarters, int overtimes, long seed) {
        this.homeName = homeName;
        this.awayName = awayName;
        this.homeBox = homeBox;
        this.awayBox = awayBox;
        this.homeQuarters = List.copyOf(homeQuarters);
        this.awayQuarters = List.copyOf(awayQuarters);
        this.overtimes = overtimes;
        this.seed = seed;
    }

    public int getHomeScore() {
        return homeBox.getPoints();
    }

    public int getAwayScore() {
        return awayBox.getPoints();
    }

    public boolean isHomeWin() {
        return getHomeScore() > getAwayScore();
    }

    public String getWinnerName() {
        return isHomeWin() ? homeName : awayName;
    }

    /** Period labels: Q1..Q4, then OT, 2OT, 3OT... */
    public List<String> getPeriodLabels() {
        java.util.ArrayList<String> labels = new java.util.ArrayList<>();
        for (int i = 0; i < homeQuarters.size(); i++) {
            if (i < MatchEngine.QUARTERS) {
                labels.add("Q" + (i + 1));
            } else {
                int ot = i - MatchEngine.QUARTERS + 1;
                labels.add(ot == 1 ? "OT" : ot + "OT");
            }
        }
        return labels;
    }
}
