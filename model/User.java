package model;


import model.UnitSystem;
import model.Person;
import model.Gender;
import model.BMICategory;
import model.BMICalculator;


public class User extends Person {
     private static int idCounter = 1;   // static user-ID counter

    private int userId;
    private UnitSystem units;
    private double weight;   // kg or lb, depending on units
    private double height;   // cm or in, depending on units
    private String goal;

    public User(String name, int age, Gender gender, UnitSystem units,
                double weight, double height, String goal) {
        super(name, age, gender);
        setUnits(units);
        setWeight(weight);
        setHeight(height);
        this.goal = goal;
        this.userId = idCounter++;
    }

    public User(String name, int age, Gender gender, UnitSystem units,double weight, double height) {
        this(name, age, gender, units, weight, height, "Stay healthy");
    }

    public int getUserId() { return userId; }

    public UnitSystem getUnits() { return units; }

    public void setUnits(UnitSystem units) {
        if (units == null) {
            throw new IllegalArgumentException("Choose a unit system.");
        }
        this.units = units;
    }

    public double getWeight() { return weight; }

    public void setWeight(double weight) {
        if (weight <= 0) {
            throw new IllegalArgumentException("Weight must be positive.");
        }
        this.weight = weight;
    }

    public double getHeight() { return height; }

    public void setHeight(double height) {
        if (height <= 0) {
            throw new IllegalArgumentException("Height must be positive.");
        }
        this.height = height;
    }

    public String getGoal() { return goal; }

    public void setGoal(String goal) { this.goal = goal; }

    public double getBMI() {
        return BMICalculator.calculateBMI(weight, height, units);
    }

    public BMICategory getBMICategory() {
        return BMICalculator.getCategory(getBMI());
    }

    @Override
    public String toString() {
        return "User #" + userId + " | " + super.toString()
                + ", Weight: " + weight + " " + units.getWeightUnit()
                + ", Height: " + height + " " + units.getHeightUnit()
                + ", Goal: " + goal
                + String.format(", BMI: %.1f (%s)", getBMI(), getBMICategory());
    }

    @Override
    public boolean equals(Object obj) {
        if (!super.equals(obj)) return false;
        User other = (User) obj;
        return units == other.units && weight == other.weight && height == other.height;
    }
}
