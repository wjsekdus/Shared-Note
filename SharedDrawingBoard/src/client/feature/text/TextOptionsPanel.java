package client.feature.text;

import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.SpinnerNumberModel;
import javax.swing.UIManager;
import javax.swing.colorchooser.AbstractColorChooserPanel;

/**
 * 텍스트를 선택하면 창 아래쪽에 나타나는 설정 영역.
 * 글자 크기, 글자 색(미리 정한 색 / RGB 선택), 굵게, 기울임, 투명도를 고른다.
 * 값이 바뀌면 setOnChange()로 받은 동작을 실행해, 입력 중인 글자에 바로 적용되게 한다.
 */
public class TextOptionsPanel extends JPanel {

    private static final Color[] PRESET_COLORS = {
            Color.BLACK, Color.RED, Color.BLUE, new Color(0, 150, 0), Color.ORANGE };
    private static final String[] PRESET_NAMES = { "검정", "빨강", "파랑", "초록", "주황" };

    private final JSpinner sizeSpinner = new JSpinner(new SpinnerNumberModel(20, 8, 72, 2));
    private final JLabel currentColorLabel = new JLabel("현재 색");
    private final ButtonGroup colorGroup = new ButtonGroup();
    private final JToggleButton[] presetButtons = new JToggleButton[PRESET_COLORS.length];
    private final JToggleButton boldButton = new JToggleButton("B");
    private final JToggleButton italicButton = new JToggleButton("I");
    /** 불투명도(%). 100 이면 완전히 진하고, 낮을수록 투명하다. 0%는 글자가 안 보이므로 10부터. */
    private final JSlider opacitySlider = new JSlider(10, 100, 100);
    private final JLabel opacityLabel = new JLabel();
    /** 투명도를 뺀 글자 색. */
    private Color baseColor = Color.BLACK;
    private Runnable onChange;
    private final JToggleButton eraserButton = new JToggleButton("지우개");
    /** 지우개 모드에서는 쓰지 않는 서식 설정. */
    private final java.util.List<javax.swing.JComponent> writingControls = new java.util.ArrayList<>();

    public TextOptionsPanel() {
        super(new FlowLayout(FlowLayout.LEFT));

        add(new JLabel("모드:"));
        JToggleButton writeButton = new JToggleButton("쓰기", true);
        ButtonGroup modeGroup = new ButtonGroup();
        for (JToggleButton button : new JToggleButton[] { writeButton, eraserButton }) {
            button.addActionListener(e -> updateWritingControls());
            modeGroup.add(button);
            add(button);
        }

        add(new JLabel("   글자 크기:"));
        sizeSpinner.addChangeListener(e -> fireChange());
        add(sizeSpinner);

        add(new JLabel("   글자 색:"));
        for (int i = 0; i < PRESET_COLORS.length; i++) {
            Color preset = PRESET_COLORS[i];
            JToggleButton button = new JToggleButton(swatch(preset));
            button.setToolTipText(PRESET_NAMES[i]);
            button.setSelected(i == 0);
            button.addActionListener(e -> setBaseColor(preset));
            colorGroup.add(button);
            presetButtons[i] = button;
            add(button);
        }

        JButton rgbButton = new JButton("RGB 색...");
        rgbButton.addActionListener(e -> {
            Color chosen = chooseRgbColor();
            if (chosen != null) {
                setBaseColor(chosen);
            }
        });
        add(rgbButton);
        add(currentColorLabel);

        add(new JLabel("   글꼴:"));
        boldButton.setFont(boldButton.getFont().deriveFont(Font.BOLD));
        boldButton.setToolTipText("굵게");
        italicButton.setFont(italicButton.getFont().deriveFont(Font.ITALIC));
        italicButton.setToolTipText("기울임");
        for (JToggleButton button : new JToggleButton[] { boldButton, italicButton }) {
            button.addActionListener(e -> fireChange());
            add(button);
        }

        add(new JLabel("   투명도:"));
        opacitySlider.addChangeListener(e -> {
            updateOpacityLabel();
            fireChange();
        });
        // 숫자 자릿수가 바뀔 때 옆 요소가 밀리지 않도록 가장 긴 값 기준으로 폭을 고정한다.
        opacityLabel.setPreferredSize(new JLabel("100%").getPreferredSize());
        // 기본 폭(200px)이면 설정 한 줄이 창 폭(1200px)을 넘어 끝부분이 잘리므로 줄인다.
        opacitySlider.setPreferredSize(new java.awt.Dimension(120, opacitySlider.getPreferredSize().height));
        add(opacitySlider);
        add(opacityLabel);

        // 모드 버튼(앞의 3개: "모드:" 글자, 쓰기, 지우개)을 뺀 나머지가 모두 서식 설정이다.
        for (int i = 3; i < getComponentCount(); i++) {
            writingControls.add((javax.swing.JComponent) getComponent(i));
        }

        setBaseColor(baseColor);
        updateOpacityLabel();
    }

    /** 지우개 모드이면 true. 마우스 아래 텍스트만 통째로 지운다. */
    public boolean isEraserMode() {
        return eraserButton.isSelected();
    }

    private void updateWritingControls() {
        boolean writing = !isEraserMode();
        for (javax.swing.JComponent control : writingControls) {
            control.setEnabled(writing);
        }
    }

    /** 설정이 바뀔 때 실행할 동작. 텍스트 도구가 입력칸을 열 때 지정한다. */
    void setOnChange(Runnable onChange) {
        this.onChange = onChange;
    }

    /** 투명도까지 반영한 글자 색. */
    public Color getColor() {
        int alpha = Math.round(opacitySlider.getValue() * 255 / 100f);
        return new Color(baseColor.getRed(), baseColor.getGreen(), baseColor.getBlue(), alpha);
    }

    public int getTextSize() {
        return (Integer) sizeSpinner.getValue();
    }

    /** Font.PLAIN / Font.BOLD / Font.ITALIC 조합. */
    public int getFontStyle() {
        return (boldButton.isSelected() ? Font.BOLD : 0) | (italicButton.isSelected() ? Font.ITALIC : 0);
    }

    /** 기존 텍스트를 고칠 때 그 텍스트의 설정을 화면에 불러온다. */
    void load(Color color, int size, int style) {
        // 불러오는 도중에는 값 하나씩 바뀔 때마다 적용하지 않는다.
        Runnable saved = onChange;
        onChange = null;
        sizeSpinner.setValue(size);
        boldButton.setSelected((style & Font.BOLD) != 0);
        italicButton.setSelected((style & Font.ITALIC) != 0);
        opacitySlider.setValue(Math.round(color.getAlpha() * 100 / 255f));
        setBaseColor(new Color(color.getRed(), color.getGreen(), color.getBlue()));
        onChange = saved;
    }

    private void setBaseColor(Color newColor) {
        baseColor = newColor;
        currentColorLabel.setIcon(swatch(newColor));
        // 미리 정한 색과 같으면 그 버튼을, 아니면 아무 버튼도 선택하지 않는다.
        colorGroup.clearSelection();
        for (int i = 0; i < PRESET_COLORS.length; i++) {
            if (PRESET_COLORS[i].equals(newColor)) {
                presetButtons[i].setSelected(true);
            }
        }
        fireChange();
    }

    private void fireChange() {
        if (onChange != null) {
            onChange.run();
        }
    }

    private void updateOpacityLabel() {
        opacityLabel.setText(opacitySlider.getValue() + "%");
    }

    /** RGB 탭 하나만 있는 색 선택 창을 띄운다. 취소하면 null. 투명도는 아래 슬라이더로 따로 정한다. */
    private Color chooseRgbColor() {
        // 한국어 기본 글자는 빨간색(D)/녹색(N)이라 R, G, B와 맞지 않아 직접 정한다.
        UIManager.put("ColorChooser.rgbRedText", "빨간색(R)");
        UIManager.put("ColorChooser.rgbGreenText", "녹색(G)");
        UIManager.put("ColorChooser.rgbBlueText", "파란색(B)");

        JColorChooser chooser = new JColorChooser(baseColor);
        String rgbName = UIManager.getString("ColorChooser.rgbNameText", chooser.getLocale());
        for (AbstractColorChooserPanel panel : chooser.getChooserPanels()) {
            if (rgbName.equals(panel.getDisplayName())) {
                panel.setColorTransparencySelectionEnabled(false);
            } else {
                chooser.removeChooserPanel(panel);
            }
        }
        Color[] chosen = new Color[1];
        javax.swing.JDialog dialog = JColorChooser.createDialog(this, "글자 색 선택", true, chooser,
                e -> chosen[0] = chooser.getColor(), null);
        dialog.setVisible(true);
        dialog.dispose();
        return chosen[0];
    }

    /** 색 견본 아이콘. */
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
