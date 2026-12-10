package nutrition;

import java.util.Objects;

/**
 * One food with its calories and protein. Immutable: all fields are final
 * and the class is final, so nobody can subclass it and change that.
 */
public final class FoodItem {
    private final String name;
    private final double calories;
    private final double proteinGrams;

    public FoodItem(String name, double calories, double proteinGrams) {
        if (name == null || name.isBlank())
            throw new IllegalArgumentException("Food name is required");
        if (calories < 0 || proteinGrams < 0)
            throw new IllegalArgumentException("Values cannot be negative");
        this.name = name;
        this.calories = calories;
        this.proteinGrams = proteinGrams;
    }

    // Overloaded constructor: protein unknown
    public FoodItem(String name, double calories) {
        this(name, calories, 0);
    }

    public String getName() { return name; }
    public double getCalories() { return calories; }
    public double getProteinGrams() { return proteinGrams; }

    @Override
    public String toString() {
        return String.format("%s (%.0f kcal)", name, calories);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FoodItem)) return false;
        FoodItem other = (FoodItem) o;
        return name.equalsIgnoreCase(other.name) && calories == other.calories;
    }

    @Override
    public int hashCode() {
        return Objects.hash(name.toLowerCase(), calories);
    }
}
