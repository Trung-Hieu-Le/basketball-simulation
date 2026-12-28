package com.basketballsim.domain;

/** Declaration order is play order: the Play-In comes before the Playoffs. */
public enum SeriesPhase {
    PLAY_IN,
    PLAYOFFS,
    /** NBA Cup knockout (single games); not part of the postseason */
    CUP,
    /** Region season: every game of the double-elimination bracket, Play-In included */
    REGION
}
