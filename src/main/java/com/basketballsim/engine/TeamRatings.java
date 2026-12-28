package com.basketballsim.engine;

/** Immutable snapshot of a team's eight ratings (1..100, 50 = league average). */
public record TeamRatings(
        String name,
        int insideScoring,
        int outsideShooting,
        int playmaking,
        int ballSecurity,
        int rebounding,
        int perimeterDefense,
        int interiorDefense,
        int discipline) {

    public double overall() {
        return (insideScoring + outsideShooting + playmaking + ballSecurity
                + rebounding + perimeterDefense + interiorDefense + discipline) / 8.0;
    }
}
