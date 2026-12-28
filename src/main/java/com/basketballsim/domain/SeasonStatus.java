package com.basketballsim.domain;

public enum SeasonStatus {
    SETUP,
    /** regular season running */
    ACTIVE,
    /** every regular-season game played, postseason not started */
    REGULAR_COMPLETE,
    PLAY_IN,
    PLAYOFFS,
    /** Finals played, the champion is known */
    COMPLETED
}
