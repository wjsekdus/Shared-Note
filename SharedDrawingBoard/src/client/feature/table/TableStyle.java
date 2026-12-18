package client.feature.table;

import java.awt.*;
import javax.swing.*;
import javax.swing.table.TableCellEditor;

record TableStyle(Color ink, Color background, Color border, int size, int flags) {
    static final TableStyle DEFAULT = new TableStyle(Color.BLACK, Color.WHITE, Color.BLACK, 14, 0);

    TableStyle {
        if (size < 8 || size > 72 || flags < 0 || flags > 3)
            throw new IllegalArgumentException("표 서식 범위 초과");
    }

    Font font() { return TableObject.CELL_FONT.deriveFont(flags, (float) size); }

    String encode() {
        return ink.getRGB() + ":" + background.getRGB() + ":" + border.getRGB() + ":" + size + ":" + flags;
    }

    static TableStyle parse(String data) {
        String[] p = data.split(":");
        return new TableStyle(new Color(Integer.parseInt(p[0])), new Color(Integer.parseInt(p[1])),
                new Color(Integer.parseInt(p[2])), Integer.parseInt(p[3]), Integer.parseInt(p[4]));
    }

    private static JButton picker(String label, Color initial) {
        JButton button = new JButton("색 선택");
        button.setBackground(initial);
        button.setForeground(initial.getRed() + initial.getGreen() + initial.getBlue() < 380 ? Color.WHITE : Color.BLACK);
        button.addActionListener(e -> {
            Color color = client.feature.support.RgbPicker.choose(button, label, button.getBackground());
            if (color != null) {
                button.putClientProperty("chosen", color);
                button.setBackground(color);
                button.setForeground(color.getRed() + color.getGreen() + color.getBlue() < 380 ? Color.WHITE : Color.BLACK);
            }
        });
        return button;
    }

    static void edit(Component parent, TableObject table, TableEditQueue queue) {
        TableStyle old = table.style;
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        JButton ink = picker("글자", old.ink);
        JButton fill = picker("배경", old.background);
        JButton line = picker("테두리", old.border);
        JCheckBox bold = new JCheckBox("굵게", old.font().isBold());
        JCheckBox italic = new JCheckBox("기울임", old.font().isItalic());
        JSpinner size = new JSpinner(new SpinnerNumberModel(old.size, 8, 72, 1));
        form.add(new JLabel("표 전체 글자 크기"));
        form.add(size);
        form.add(bold);
        form.add(italic);
        form.add(new JLabel("글자색"));
        form.add(ink);
        form.add(new JLabel("배경색"));
        form.add(fill);
        form.add(new JLabel("테두리색"));
        form.add(line);
        form.add(new JLabel("색을 고르면 해당 색을 모든 셀에 적용합니다."));
        if (JOptionPane.showConfirmDialog(parent, form, "표 서식",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        var style = new TableStyle(ink.getBackground(), fill.getBackground(), line.getBackground(),
                (int) size.getValue(), (bold.isSelected() ? Font.BOLD : 0) | (italic.isSelected() ? Font.ITALIC : 0));
        queue.submit(table.getId(), current -> current.styled(style,
                ink.getClientProperty("chosen") != null, fill.getClientProperty("chosen") != null));
    }

    static void editCell(Component parent, TableObject table, TableEditQueue queue, int row, int col) {
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        JButton ink = picker("셀 글자색", table.ink(row, col));
        JButton fill = picker("셀 배경색", table.fill(row, col));
        form.add(new JLabel("글자색"));
        form.add(ink);
        form.add(new JLabel("배경색"));
        form.add(fill);
        int choice = JOptionPane.showOptionDialog(parent, form, (row + 1) + "행 " + (col + 1) + "열",
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null,
                new String[]{"적용", "표 기본색으로", "취소"}, "적용");
        if (choice != 0 && choice != 1) return;
        Color fg = (Color) ink.getClientProperty("chosen");
        Color bg = (Color) fill.getClientProperty("chosen");
        queue.submit(table.getId(), current -> current.withColors(row, col, fg, bg, choice == 1));
    }

    void install(JTable grid, java.util.function.Supplier<TableObject> view) {
        grid.setDefaultEditor(Object.class, new CellEditor(view));
        JTextArea label = new JTextArea();
        label.setLineWrap(true);
        label.setWrapStyleWord(true);
        label.setFont(font());
        grid.setDefaultRenderer(Object.class, (table, value, selected, focus, row, col) -> {
            label.setText(value == null ? "" : value.toString());
            label.setBackground(selected ? table.getSelectionBackground() : view.get().fill(row, col));
            label.setForeground(selected ? table.getSelectionForeground() : view.get().ink(row, col));
            return label;
        });
    }

    private class CellEditor extends AbstractCellEditor implements TableCellEditor {
        final JTextArea area = new JTextArea();

        private final java.util.function.Supplier<TableObject> view;

        CellEditor(java.util.function.Supplier<TableObject> view) {
            this.view = view;
            area.setFont(font());
            area.setLineWrap(true);
            area.setWrapStyleWord(true);
            area.setToolTipText("Enter 줄바꿈 · Ctrl+Enter 저장");
            area.registerKeyboardAction(e -> stopCellEditing(), KeyStroke.getKeyStroke("ctrl ENTER"),
                    JComponent.WHEN_FOCUSED);
        }

        public Object getCellEditorValue() { return area.getText(); }

        public Component getTableCellEditorComponent(JTable grid, Object value, boolean selected, int r, int c) {
            area.setForeground(view.get().ink(r, c));
            area.setBackground(view.get().fill(r, c));
            area.setText(value == null ? "" : value.toString());
            area.selectAll();
            return area;
        }
    }
}
