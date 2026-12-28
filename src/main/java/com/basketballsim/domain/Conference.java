package com.basketballsim.domain;

/** Four conferences of three divisions each. Declaration order is the bracket order (left half, right half). */
public enum Conference {
    EAST("East"),
    WEST("West"),
    NORTH("North"),
    SOUTH("South");

    private final String label;

    Conference(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
