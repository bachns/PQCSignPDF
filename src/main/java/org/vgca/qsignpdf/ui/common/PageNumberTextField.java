package org.vgca.qsignpdf.ui.common;

import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.geometry.Pos;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;

import java.util.function.UnaryOperator;

public class PageNumberTextField extends TextField {

    private final IntegerProperty value = new SimpleIntegerProperty(this, "value", 0);
    private final IntegerProperty numberOfPages = new SimpleIntegerProperty(this, "numberOfPages", 0);

    public PageNumberTextField() {
        setText("1");
        setAlignment(Pos.CENTER_RIGHT);

        UnaryOperator<TextFormatter.Change> filter = this::filterInput;

        setTextFormatter(new TextFormatter<>(filter));

        textProperty().addListener((observable, oldValue, newValue) -> {
            try {
                setValue(Integer.parseInt(newValue));
            } catch (NumberFormatException e) {
                // Ignore invalid numbers
            }
        });
    }

    private TextFormatter.Change filterInput(TextFormatter.Change change) {
        if (!change.isAdded()) {
            return change;
        }

        String newText = change.getControlNewText();
        if (newText.isEmpty()) {
            return change;
        }

        // Allow quoting logic (existing logic preserved)
        if (change.getText().equals("\"")) {
            if (!change.getControlText().contains("\"")) {
                change.setText("\"\"");
                return change;
            }
            return null;
        }

        // Reject non-numeric characters
        if (change.getText().matches("\\D")) {
            return null;
        }

        // Validate number range
        try {
            String valStr = newText.replace("\"", "");
            int newValue = Integer.parseInt(valStr);
            if (newValue < 1 || newValue > getNumberOfPages()) {
                return null;
            }
        } catch (NumberFormatException e) {
            return null;
        }

        return change;
    }

    public final int getValue() {
        return value.get();
    }

    public final void setValue(int value) {
        this.value.set(value);
        this.setText(String.valueOf(value));
    }

    public final IntegerProperty valueProperty() {
        return value;
    }

    public final int getNumberOfPages() {
        return numberOfPages.get();
    }

    public final void setNumberOfPages(int numberOfPages) {
        this.numberOfPages.set(numberOfPages);
    }

    public final IntegerProperty numberOfPagesProperty() {
        return numberOfPages;
    }
}