package client.feature.shape;

import java.awt.*;
import javax.swing.*;

final class ShapeOptionsPanel extends JPanel {
    final JToggleButton scale = new JToggleButton("크기");
    final JToggleButton transform = new JToggleButton("회전");
    final JToggleButton erase = new JToggleButton("지우개");
    final JSpinner width = new JSpinner(new SpinnerNumberModel(3, 1, 20, 1));
    final JButton color = new JButton("선 색");
    ShapeObject.Kind kind = ShapeObject.Kind.LINE;

    ShapeOptionsPanel() {
        super(new FlowLayout(FlowLayout.LEFT));
        transform.setToolTipText("객체 가장자리를 잡고 중심 주위로 드래그하세요.");
        ButtonGroup modes = new ButtonGroup();
        String[] labels = {"직선", "사각형", "원", "삼각형"};
        for (var value : ShapeObject.Kind.values()) {
            var button = new JToggleButton(labels[value.ordinal()], value == kind);
            button.addActionListener(e -> kind = value);
            modes.add(button);
            add(button);
        }
        modes.add(transform);
        modes.add(scale);
        modes.add(erase);
        add(transform);
        add(scale);
        add(erase);
        add(new JLabel("굵기"));
        add(width);
        color.setBackground(Color.BLACK);
        color.setForeground(Color.WHITE);
        color.addActionListener(e -> {
            Color next = client.feature.support.RgbPicker.choose(this, "선 색", color.getBackground());
            if (next != null) {
                color.setBackground(next);
                color.setForeground(next.getRed() + next.getGreen() + next.getBlue() > 380 ? Color.BLACK : Color.WHITE);
            }
        });
        add(color);
    }
}
