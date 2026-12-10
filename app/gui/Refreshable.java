package gui;

import javafx.scene.Parent;

public interface Refreshable {
    Parent getView();

    void refresh();
}
