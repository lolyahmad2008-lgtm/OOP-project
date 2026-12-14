package model;

public final class Model {
    private Model() {
    }

    public interface Trackable {
        double getScore();
        String getSummary();
    }

    public enum Gender {
        MALE, FEMALE
    }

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

    public enum BMICategory {
        UNDERWEIGHT, NORMAL, OVERWEIGHT, OBESE
    }

    public static class BMICalculator {
        public static double calculateBMI(double weight, double height, UnitSystem units) {
            if (units == UnitSystem.POUNDS_INCHES) {
                // weight in pounds, height in inches
                return 703 * weight / (height * height);
            } else {
                // weight in kg, height in cm
                double heightM = height / 100.0;
                return weight / (heightM * heightM);
            }
        }

        public static BMICategory getCategory(double bmi) {
            if (bmi < 18.5) {
                return BMICategory.UNDERWEIGHT;
            } else if (bmi < 25) {
                return BMICategory.NORMAL;
            } else if (bmi < 30) {
                return BMICategory.OVERWEIGHT;
            } else {
                return BMICategory.OBESE;
            }
        }
    }

    public abstract static class Person {
        private String name;
        private int age;
        private Gender gender;

        public Person(String name, int age, Gender gender) {
            setName(name);
            setAge(age);
            setGender(gender);
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            if (name == null || name.trim().isEmpty()) {
                throw new IllegalArgumentException("Name can't be empty.");
            }
            this.name = name.trim();
        }

        public int getAge() { return age; }

        public void setAge(int age) {
            if (age < 0) {
                throw new IllegalArgumentException("Age can't be negative.");
            }
            this.age = age;
        }

        public Gender getGender() { return gender; }

        public void setGender(Gender gender) {
            if (gender == null) {
                throw new IllegalArgumentException("Gender can't be null.");
            }
            this.gender = gender;
        }

        @Override
        public String toString() {
            return "Name: " + name + ", Age: " + age + ", Gender: " + gender;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (obj == null || getClass() != obj.getClass()) {
                return false;
            }
            Person other = (Person) obj;
            return name.equalsIgnoreCase(other.name)
                    && age == other.age
                    && gender == other.gender;
        }
    }

    public static class User extends Person {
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
            if (!super.equals(obj)) {
                return false;
            }
            User other = (User) obj;
            return units == other.units && weight == other.weight && height == other.height;
        }
    }
}
