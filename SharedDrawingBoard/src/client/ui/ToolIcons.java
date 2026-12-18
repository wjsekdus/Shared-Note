package client.ui;

import java.awt.Image;
import java.util.HashMap;
import java.util.Map;
import javax.swing.AbstractButton;
import javax.swing.ImageIcon;

/** 도구 모음과 참여자 커서가 같은 Lucide 리소스를 사용한다. */
final class ToolIcons {
    private static final Map<String, ImageIcon> cache = new HashMap<>();

    static String name(String type) {
        return switch (type == null ? "" : type) {
            case "stroke" -> "pencil";
            case "shape" -> "shapes";
            case "text" -> "type";
            case "table" -> "table";
            case "calendar" -> "calendar-days";
            case "test" -> "square-dashed";
            default -> "mouse-pointer-2";
        };
    }

    static ImageIcon icon(String name, int size) {
        return cache.computeIfAbsent(name + size, key -> {
            var resource = ToolIcons.class.getResource("icons/" + name + ".png");
            if (resource == null) return null;
            Image image = new ImageIcon(resource).getImage();
            return new ImageIcon(image.getScaledInstance(size, size, Image.SCALE_SMOOTH));
        });
    }

    static void apply(AbstractButton button, String name) {
        String label = button.getText();
        button.setToolTipText(label);
        button.getAccessibleContext().setAccessibleName(label);
        var icon = icon(name, 23);
        if (icon != null) {
            button.setIcon(icon);
            button.setText(null);
        }
    }
}
