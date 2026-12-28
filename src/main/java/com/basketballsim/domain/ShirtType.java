package com.basketballsim.domain;

/**
 * Pattern of a team's (or referee's) shirt badge. The 27 values and their CSS classes are the same as in
 * football-simulation (static/css/shirt.css is copied unchanged): the CSS class of SOLID is "shirt-solid",
 * of PLASMA_GRADIENT "shirt-plasma-gradient", and so on.
 */
public enum ShirtType {
    SOLID("Solid"),
    SLEEVES("Sleeves"),
    GRADIENT("Gradient"),
    PLASMA_GRADIENT("Plasma Gradient"),
    BURST_GRADIENT("Burst Gradient"),
    HALF_VERTICAL("Vertical Half"),
    HALF_HORIZONTAL("Horizontal Half"),
    DIAGONAL("Diagonal"),
    LINE_VERTICAL("Vertical Line"),
    LINE_HORIZONTAL("Horizontal Line"),
    SASH("Sash"),
    STRIPES_VERTICAL("Vertical Stripes"),
    STRIPES_HORIZONTAL("Horizontal Stripes"),
    STRIPES_DIAGONAL("Diagonal Stripes"),
    CHECKERED("Checkered"),
    DIAMOND("Diamond"),
    FLAG_GRID("Grid Flags"),
    TRIANGLE_GRID("Grid Triangles"),
    CROSS_FINE("Fine Cross"),
    DOTS("Dots"),
    CONCENTRIC("Concentric"),
    FLOWER("Flower"),
    WAVE("Wave"),
    HERRINGBONE("Herringbone"),
    FIREWORK("Firework"),
    TRIBAL("Tribal"),
    CONFETTI("Confetti");

    private final String label;

    ShirtType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** CSS class from shirt.css, e.g. STRIPES_VERTICAL -> "shirt-stripes-vertical". */
    public String getCssClass() {
        return "shirt-" + name().toLowerCase().replace('_', '-');
    }
}
