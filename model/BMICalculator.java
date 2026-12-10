package model;


public class BMICalculator {
   public static double calculateBMI(double weight, double height, UnitSystem units) {
        if (units == UnitSystem.POUNDS_INCHES) {
            return 703 * weight / (height * height);
        } else {
            double heightM = height / 100.0;
            return weight / (heightM * heightM);
        }
    }

    public static BMICategory getCategory(double bmi) {
        if (bmi < 18.5) return BMICategory.UNDERWEIGHT;
        else if (bmi < 25) return BMICategory.NORMAL;
        else if (bmi < 30) return BMICategory.OVERWEIGHT;
        else return BMICategory.OBESE;
    }
    }
