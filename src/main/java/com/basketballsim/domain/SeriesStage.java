package com.basketballsim.domain;

/**
 * Where a series sits in a bracket. LEAGUE/CUP use CONFERENCE, SEMI, FINAL and THIRD; a REGION season (double
 * elimination, see RegionBracketPlanner) uses PLAYIN, WINNER, LOWER, FOURTH, LFINAL and GRAND. Names stay within the
 * 12 characters of the column.
 */
public enum SeriesStage {
    /** Play-In games and every round played inside one conference (up to the conference final) */
    CONFERENCE,
    /** Cross-conference semifinals: EAST v WEST and NORTH v SOUTH */
    SEMI,
    FINAL,
    /** Single game between the two semifinal losers */
    THIRD,
    /** Region: play-in game for the seeds below the direct spots */
    PLAYIN,
    /** Region: Winner bracket, up to and including the Winner Final */
    WINNER,
    /** Region: Lower bracket rounds before the 4th-place match */
    LOWER,
    /** Region: 4th-place match (its loser finishes 4th, its winner plays the Lower Final) */
    FOURTH,
    /** Region: Lower Final (its loser finishes 3rd, its winner plays the Grand Final) */
    LFINAL,
    /** Region: Grand Final (winner 1st, loser 2nd) */
    GRAND
}
