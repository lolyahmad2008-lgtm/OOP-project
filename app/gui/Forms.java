package gui;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

public final class Forms {
    private Forms() {
    }

    public static GridPane grid() {
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        return grid;
    }

    public static Label title(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #2e7d6b;");
        return label;
    }

    public static VBox section(String heading, Node... content) {
        VBox box = new VBox(8);
        box.getChildren().add(title(heading));
        box.getChildren().addAll(content);
        box.setPadding(new Insets(12));
        box.setStyle("-fx-background-color: white; -fx-background-radius: 8; "
                + "-fx-border-color: #d8e3df; -fx-border-radius: 8;");
        return box;
    }

    public static VBox page(Node... sections) {
        VBox page = new VBox(12, sections);
        page.setPadding(new Insets(14));
        page.setStyle("-fx-background-color: #f2f6f4;");
        return page;
    }

    public static double readDouble(TextField field, String name, double min, double max) {
        String text = field.getText().trim();
        try {
            double value = Double.parseDouble(text);
            if (value < min || value > max) {
                throw new IllegalArgumentException(name + " must be between " + fmt(min) + " and " + fmt(max) + ".");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(name + " must be a number.");
        }
    }

    public static int readInt(TextField field, String name, int min, int max) {
        String text = field.getText().trim();
        try {
            int value = Integer.parseInt(text);
            if (value < min || value > max) {
                throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ".");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(name + " must be a whole number.");
        }
    }

    private static String fmt(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }
}
