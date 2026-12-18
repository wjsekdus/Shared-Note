package client.feature.support;

import java.awt.*;
import javax.swing.*;
import javax.swing.colorchooser.AbstractColorChooserPanel;

public final class RgbPicker {
    private RgbPicker() {}

    public static Color choose(Component parent, String title, Color color) {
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
        JDialog dialog = JColorChooser.createDialog(parent, title, true, chooser,
                e -> chosen[0] = chooser.getColor(), null);
        dialog.setVisible(true);
        dialog.dispose();
        return chosen[0];
    }
}
