package com.basketballsim.domain;

public enum Conference {
    EAST("East"),
    WEST("West");

    private final String label;

    Conference(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
