package nutrition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** A meal of one type that is composed of food items. */
public class Meal {
    private final MealType type;
    private final List<FoodItem> items = new ArrayList<>();

    public Meal(MealType type) {
        if (type == null)
            throw new IllegalArgumentException("Meal type is required");
        this.type = type;
    }

    public MealType getType() { return type; }

    /** Read-only view, so callers cannot change the meal behind its back. */
    public List<FoodItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public void addItem(FoodItem item) {
        if (item == null)
            throw new IllegalArgumentException("Food item cannot be null");
        items.add(item);
    }

    /** Removes one matching item; returns false if it was not in the meal. */
    public boolean removeItem(FoodItem item) {
        return items.remove(item);
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public double getTotalCalories() {
        return items.stream().mapToDouble(FoodItem::getCalories).sum();
    }

    public double getTotalProtein() {
        return items.stream().mapToDouble(FoodItem::getProteinGrams).sum();
    }

    @Override
    public String toString() {
        String list = items.isEmpty()
                ? "(empty)"
                : items.stream().map(FoodItem::toString).collect(Collectors.joining(", "));
        return String.format("%s: %s = %.0f kcal", type.getDisplayName(), list, getTotalCalories());
    }
}
