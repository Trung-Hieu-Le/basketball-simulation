package com.basketballsim.domain;

/**
 * LEAGUE = regular season + Play-In + Playoffs. CUP = group stage + knockout (no regular season).
 * REGION = hand-picked teams, optional Play-In, then a double-elimination bracket (Winner + Lower bracket).
 */
public enum SeasonType {
    LEAGUE("League"),
    CUP("Cup"),
    REGION("Region");

    private final String label;

    SeasonType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** URL-friendly lower-case name, e.g. "league". */
    public String getSlug() {
        return name().toLowerCase();
    }

    public static SeasonType parseOrDefault(String value) {
        if (value == null) {
            return LEAGUE;
        }
        for (SeasonType t : values()) {
            if (t.name().equalsIgnoreCase(value.trim())) {
                return t;
            }
        }
        return LEAGUE;
    }
}
