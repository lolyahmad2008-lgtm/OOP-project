package model;


public enum UnitSystem {
  
    METRIC("kg", "cm"),
    POUNDS_INCHES("lb", "in");

    private final String weightUnit;
    private final String heightUnit;

    UnitSystem(String weightUnit, String heightUnit) {
        this.weightUnit = weightUnit;
        this.heightUnit = heightUnit;
    }

    public String getWeightUnit() { return weightUnit; }
    public String getHeightUnit() { return heightUnit; }

}
