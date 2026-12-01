package de.exit.artnet2view.core.model;

/**
 * Types of modular 4-point (F34) and 3-point (F33) truss elements.
 */
public enum TrussType {
    STRAIGHT_1M(1.0, "Straight 1m", false),
    STRAIGHT_2M(2.0, "Straight 2m", false),
    STRAIGHT_3M(3.0, "Straight 3m", false),
    CORNER_90(0.5, "90° Corner", false),
    T_JOINT(0.5, "T-Joint", false),
    BASE_PLATE(0.1, "Base Plate", false),
    TRI_STRAIGHT_1M(1.0, "3-Punkt 1m", true),
    TRI_STRAIGHT_2M(2.0, "3-Punkt 2m", true),
    TRI_STRAIGHT_3M(3.0, "3-Punkt 3m", true),
    TRI_CORNER_90(0.5, "3-Punkt 90°-Ecke", true);

    private final double lengthMeters;
    private final String displayName;
    private final boolean threePoint;

    TrussType(double lengthMeters, String displayName, boolean threePoint) {
        this.lengthMeters = lengthMeters;
        this.displayName = displayName;
        this.threePoint = threePoint;
    }

    public double getLengthMeters() {
        return lengthMeters;
    }

    public String getDisplayName() {
        return displayName;
    }

    /**
     * Returns whether this truss element is a 3-point triangular (F33) truss.
     *
     * @return {@code true} for 3-point trusses, {@code false} for 4-point trusses/base plates
     */
    public boolean isThreePoint() {
        return threePoint;
    }
}
