package client.feature.drawing;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JToggleButton;
import javax.swing.UIManager;
import javax.swing.colorchooser.AbstractColorChooserPanel;

/**
 * 펜을 선택하면 창 아래쪽에 나타나는 설정 영역. 두 줄로 되어 있다.
 * 윗줄: 모드 (그리기, 형광펜, 분무기, 직선, 사각형, 원, 삼각형, 지우개)
 * 아랫줄: 색상, 굵기
 * PenTool은 마우스를 누를 때마다 여기서 현재 값을 읽는다.
 */
public class PenOptionsPanel extends JPanel {

    private static final Color[] PRESET_COLORS = {
            Color.BLACK, Color.RED, Color.BLUE, new Color(0, 150, 0), Color.ORANGE, Color.YELLOW };
    private static final String[] PRESET_NAMES = { "검정", "빨강", "파랑", "초록", "주황", "노랑" };

    private final JSlider widthSlider = new JSlider(1, 20, 3);
    private final JLabel widthLabel = new JLabel();
    private final JLabel currentColorLabel = new JLabel("현재 색");
    private final ButtonGroup colorGroup = new ButtonGroup();
    /** 지우개 모드에서는 쓰지 않는 색상·굵기 설정. */
    private final List<JComponent> drawingControls = new ArrayList<>();
    private Color color = Color.BLACK;
    private PenMode mode = PenMode.DRAW;

    public PenOptionsPanel() {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        JPanel modeRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JPanel settingRow = new JPanel(new FlowLayout(FlowLayout.LEFT));
        add(modeRow);
        add(settingRow);

        modeRow.add(new JLabel("모드:"));
        ButtonGroup modeGroup = new ButtonGroup();
        for (PenMode m : PenMode.values()) {
            JToggleButton button = new JToggleButton(m.label, m == mode);
            button.addActionListener(e -> {
                mode = m;
                updateDrawingControls();
            });
            modeGroup.add(button);
            modeRow.add(button);
        }

        settingRow.add(new JLabel("색상:"));
        for (int i = 0; i < PRESET_COLORS.length; i++) {
            Color preset = PRESET_COLORS[i];
            JToggleButton button = new JToggleButton(swatch(preset));
            button.setToolTipText(PRESET_NAMES[i]);
            button.setSelected(i == 0);
            button.addActionListener(e -> setColor(preset));
            colorGroup.add(button);
            settingRow.add(button);
            drawingControls.add(button);
        }

        JButton customButton = new JButton("다른 색...");
        customButton.addActionListener(e -> {
            Color chosen = chooseRgbColor();
            if (chosen != null) {
                // 목록에 없는 색일 수 있으므로 미리 정한 색 버튼의 선택 표시를 지운다.
                colorGroup.clearSelection();
                setColor(chosen);
            }
        });
        settingRow.add(customButton);
        settingRow.add(currentColorLabel);

        settingRow.add(new JLabel("   굵기:"));
        widthSlider.addChangeListener(e -> updateWidthLabel());
        // 숫자 자릿수가 바뀔 때 글자가 잘리거나 옆 요소가 밀리지 않도록 가장 긴 값 기준으로 폭을 고정한다.
        widthLabel.setPreferredSize(new JLabel(widthSlider.getMaximum() + "px").getPreferredSize());
        settingRow.add(widthSlider);
        settingRow.add(widthLabel);
        drawingControls.add(customButton);
        drawingControls.add(currentColorLabel);
        drawingControls.add(widthSlider);
        drawingControls.add(widthLabel);

        setColor(color);
        updateWidthLabel();
    }

    /** 현재 모드. 지우개(ERASER)는 마우스 아래 펜 선·도형만 통째로 지운다. */
    public PenMode getMode() {
        return mode;
    }

    public Color getColor() {
        return color;
    }

    public int getStrokeWidth() {
        return widthSlider.getValue();
    }

    private void setColor(Color newColor) {
        color = newColor;
        currentColorLabel.setIcon(swatch(newColor));
    }

    /** RGB 탭 하나만 있는 색 선택 창을 띄운다. 취소하면 null. */
    private Color chooseRgbColor() {
        // 한국어 기본 글자는 빨간색(D)/녹색(N)이라 R, G, B와 맞지 않아 직접 정한다.
        UIManager.put("ColorChooser.rgbRedText", "빨간색(R)");
        UIManager.put("ColorChooser.rgbGreenText", "녹색(G)");
        UIManager.put("ColorChooser.rgbBlueText", "파란색(B)");

        JColorChooser chooser = new JColorChooser(color);
        String rgbName = UIManager.getString("ColorChooser.rgbNameText", chooser.getLocale());
        for (AbstractColorChooserPanel panel : chooser.getChooserPanels()) {
            if (rgbName.equals(panel.getDisplayName())) {
                // 선 데이터에는 투명도가 저장되지 않으므로 알파 설정은 숨긴다.
                panel.setColorTransparencySelectionEnabled(false);
            } else {
                chooser.removeChooserPanel(panel);
            }
        }

        // 기본 미리보기(예시 글자 등) 대신 현재 색(위)과 고르는 색(아래)만 나란히 보여 준다.
        chooser.setPreviewPanel(new JPanel());
        Color current = color;
        JComponent compare = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                int half = getHeight() / 2;
                g.setColor(current);
                g.fillRect(0, 0, getWidth(), half);
                g.setColor(chooser.getColor());
                g.fillRect(0, half, getWidth(), getHeight() - half);
                g.setColor(Color.GRAY);
                g.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
            }
        };
        compare.setPreferredSize(new Dimension(60, 80));
        compare.setToolTipText("위: 현재 색 / 아래: 선택한 색");
        chooser.getSelectionModel().addChangeListener(e -> compare.repaint());
        JPanel compareHolder = new JPanel(new GridBagLayout());
        compareHolder.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        compareHolder.add(compare);
        chooser.add(compareHolder, BorderLayout.EAST);

        Color[] chosen = new Color[1];
        JDialog dialog = JColorChooser.createDialog(this, "펜 색 선택", true, chooser,
                e -> chosen[0] = chooser.getColor(), null);
        dialog.setVisible(true);
        dialog.dispose();
        return chosen[0];
    }

    private void updateDrawingControls() {
        boolean drawing = mode != PenMode.ERASER;
        for (JComponent control : drawingControls) {
            control.setEnabled(drawing);
        }
    }

    private void updateWidthLabel() {
        widthLabel.setText(widthSlider.getValue() + "px");
    }

    /** 색 견본 아이콘. 버튼 배경색은 운영체제 화면 스타일에 따라 안 보일 수 있어 아이콘으로 표시한다. */
    private static ImageIcon swatch(Color c) {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(c);
        g.fillRect(0, 0, 16, 16);
        g.setColor(Color.GRAY);
        g.drawRect(0, 0, 15, 15);
        g.dispose();
        return new ImageIcon(image);
    }
}
