package com.basketballsim.engine;

import lombok.Getter;

/** Team box score of one match. Mutated only by {@link MatchEngine}. */
@Getter
public final class TeamBox {

    int points;
    int possessions;
    int fgm;
    int fga;
    int tpm;
    int tpa;
    int ftm;
    int fta;
    int oreb;
    int dreb;
    int turnovers;
    int fouls;
    int technicals;

    public int getRebounds() {
        return oreb + dreb;
    }

    public double getFgPct() {
        return fga == 0 ? 0.0 : fgm * 100.0 / fga;
    }

    public double getTpPct() {
        return tpa == 0 ? 0.0 : tpm * 100.0 / tpa;
    }

    public double getFtPct() {
        return fta == 0 ? 0.0 : ftm * 100.0 / fta;
    }
}
