package client.feature.text;

import java.awt.Color;
import java.awt.Component;
import java.awt.Insets;
import java.awt.Point;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import client.core.AddObjectCommand;
import client.core.HistoryManager;
import client.core.ObjectManager;
import client.core.RemoveObjectCommand;
import client.ui.CanvasPanel;
import common.CanvasObject;
import common.Tool;

/**
 * 빈 곳을 클릭하면 그 위치에 입력칸을 띄워 새 텍스트를 쓰고,
 * 기존 텍스트를 클릭하면 같은 입력칸으로 내용을 고친다.
 * Enter 또는 입력칸 밖 클릭(포커스 이동)으로 확정, Esc 로 취소한다.
 * 지우개 모드에서는 클릭하거나 드래그로 지나간 텍스트만 통째로 지운다.
 * 입력 중인 글자는 이 도구 안에만 있고, 확정하는 순간 Command 하나로 서버에 보낸다.
 */
public class TextTool implements Tool {

    private final HistoryManager historyManager;
    private final ObjectManager objectManager;
    private final TextOptionsPanel options;

    /** 지금 열려 있는 입력칸. 없으면 null. */
    private JTextPane editor;
    /** 고치는 중인 기존 텍스트. 새로 쓰는 중이면 null. */
    private TextObject editing;
    /** 지우개 모드로 누르고 있는 중이면 true. */
    private final client.feature.support.MoveDrag move = new client.feature.support.MoveDrag();
    private final client.feature.support.RotationDrag rotation = new client.feature.support.RotationDrag();
    private boolean erasing;
    /** 이번 드래그에서 이미 삭제를 요청한 텍스트 ID. */
    private final Set<String> erasedIds = new HashSet<>();

    /** 입력칸을 올린 캔버스. 캔버스 좌표를 화면 위치로 바꿀 때 쓴다. */
    private CanvasPanel canvas;

    /** 입력칸에 쓰는 글자의 위치(캔버스 좌표). 서식(색·크기·스타일)은 확정할 때 설정 영역에서 읽는다. */
    private int x;
    private int y;

    public TextTool(HistoryManager historyManager, ObjectManager objectManager, TextOptionsPanel options) {
        this.historyManager = historyManager;
        this.objectManager = objectManager;
        this.options = options;
    }

    @Override
    public void mousePressed(MouseEvent e) {
        // 입력 중에 캔버스를 누르면 먼저 지금 입력을 확정하고, 이번 클릭으로는 새 입력칸을 열지 않는다.
        if (editor != null) {
            finishEditing(true);
            return;
        }
        if (options.move.isSelected()) {
            move.begin(findTextAt(e.getX(), e.getY()), e);
            return;
        }
        if (options.transform.isSelected() || options.scale.isSelected()) {
            TextObject selected = findTextAt(e.getX(), e.getY());
            if (selected != null) {
                if (options.transform.isSelected()) {
                    rotation.begin(selected, selected.center(), e);
                    return;
                }
                var next = selected.transform.editSize(options);
                if (next != null && !next.equals(selected.transform))
                    historyManager.executeCommand(new EditTextCommand(selected, selected.transformed(next)));
            }
            return;
        }
        erasing = options.isEraserMode();
        if (erasing) {
            erasedIds.clear();
            eraseAt(e.getX(), e.getY());
            return;
        }
        TextObject target = findTextAt(e.getX(), e.getY());
        editing = target;
        if (target != null) {
            x = target.getX();
            y = target.getY();
            // 고칠 텍스트의 서식을 설정 영역에 불러와, 설정을 바꾸면 그 텍스트의 서식이 바뀌게 한다.
            options.load(target.getColor(), target.getSize(), target.getStyle());
        } else {
            x = e.getX();
            y = e.getY();
        }
        openEditor((CanvasPanel) e.getComponent(), target == null ? "" : target.getText());
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (rotation.drag(e)) return;
        if (move.drag(e)) return;
        // 쓰기 모드에서는 드래그 동작이 없다. 지우개 모드에서는 지나가는 텍스트를 지운다.
        if (erasing) {
            eraseAt(e.getX(), e.getY());
        }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        var turn = rotation.finish(e);
        if (turn != null) {
            if (objectManager.getObjectById(turn.id()) instanceof TextObject current) {
                historyManager.executeCommand(new EditTextCommand(current, current.turned(turn.degrees())));
            }
            return;
        }
        var change = move.finish(e);
        if (change != null) {
            if (objectManager.getObjectById(change.id()) instanceof TextObject current) {
                TextObject moved = current.transformed(current.transform);
                moved.move(change.dx(), change.dy());
                historyManager.executeCommand(new EditTextCommand(current, moved));
            }
            return;
        }
        erasing = false;
    }

    /**
     * (x, y)에서 맨 위에 그려진 텍스트 하나를 통째로 지운다. 펜 선 등 다른 종류는 지우지 않는다.
     * 서버 반영 전까지 지운 텍스트가 목록에 남아 있으므로, 이번 드래그에서 요청한 ID 는 다시 보내지 않는다.
     */
    @Override
    public void drawPreview(java.awt.Graphics2D g) {
        rotation.preview(g);
        move.preview(g);
    }

    private void eraseAt(int px, int py) {
        TextObject target = findTextAt(px, py);
        if (target != null && erasedIds.add(target.getId())) {
            historyManager.executeCommand(new RemoveObjectCommand(target));
        }
    }

    /** (x, y)에서 맨 위에 그려진 텍스트. 없으면 null. 다른 종류의 객체는 건너뛴다. */
    private TextObject findTextAt(int px, int py) {
        List<CanvasObject> objects = objectManager.getObjects();
        for (int i = objects.size() - 1; i >= 0; i--) {
            if (objects.get(i) instanceof TextObject text && text.contains(px, py)) {
                return text;
            }
        }
        return null;
    }

    private void openEditor(CanvasPanel canvas, String initialText) {
        this.canvas = canvas;
        JTextPane field = new JTextPane();
        field.setText(initialText);
        if (editing != null) editing.restore(field.getStyledDocument());
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.GRAY),
                BorderFactory.createEmptyBorder(0, 1, 0, 1)));
        editor = field;
        if (editing == null)
            field.setCharacterAttributes(TextObject.attributes(options.getColor(), options.getTextSize(), options.getFontStyle()), true);
        field.addCaretListener(event -> {
            int offset = Math.min(event.getDot(), event.getMark());
            if (editor == null || offset >= field.getDocument().getLength()) return;
            var attrs = field.getStyledDocument().getCharacterElement(offset).getAttributes();
            options.load(javax.swing.text.StyleConstants.getForeground(attrs),
                    javax.swing.text.StyleConstants.getFontSize(attrs),
                    (javax.swing.text.StyleConstants.isBold(attrs) ? 1 : 0)
                    | (javax.swing.text.StyleConstants.isItalic(attrs) ? 2 : 0));
        });
        resizeEditor();
        options.setOnChange(this::applyOptions);

        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                SwingUtilities.invokeLater(() -> { if (editor == field) resizeEditor(); });
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                SwingUtilities.invokeLater(() -> { if (editor == field) resizeEditor(); });
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                SwingUtilities.invokeLater(() -> { if (editor == field) resizeEditor(); });
            }
        });
        field.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    e.consume();
                    finishEditing(true);
                } else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    finishEditing(false);
                }
            }
        });
        // 다른 도구 버튼 등을 눌러 입력칸이 포커스를 잃으면 쓰던 내용을 확정한다.
        // 단, 아래쪽 텍스트 설정이나 색 선택 창을 쓰는 동안에는 입력을 이어 간다.
        field.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                Component other = e.getOppositeComponent();
                if (other == null
                        || SwingUtilities.isDescendingFrom(other, options)
                        || SwingUtilities.getWindowAncestor(other) != SwingUtilities.getWindowAncestor(field)) {
                    return;
                }
                finishEditing(true);
            }
        });

        canvas.add(field);
        canvas.repaint();
        field.requestFocusInWindow();
        field.selectAll();
    }

    /** 설정 영역의 현재 서식을 입력칸 글자에 적용한다. */
    private void applyOptions() {
        if (editor == null) {
            return;
        }
        options.applyTo(editor);
        resizeEditor();
        editor.repaint();
        // 설정을 누르면 포커스가 설정 쪽으로 가므로, 바로 이어서 입력하고 Enter 로 확정할 수 있게 돌려준다.
        editor.requestFocusInWindow();
    }

    /** 글자 수에 맞게 입력칸 크기를 바꾼다. 테두리 안쪽 글자가 확정 후 글자 위치와 겹치도록 놓는다. */
    private void resizeEditor() {
        Insets insets = editor.getInsets();
        int width = Math.max(60, editor.getPreferredSize().width + 40);
        // x, y 는 캔버스 좌표이므로 화면 이동량을 더한 위치에 입력칸을 놓는다.
        Point screen = canvas.toScreen(x, y);
        editor.setBounds(screen.x - insets.left, screen.y - insets.top, width, editor.getPreferredSize().height);
    }

    /** 입력칸을 닫는다. commit 이 true 면 내용을 서버에 보낸다. */
    private void finishEditing(boolean commit) {
        if (editor == null) {
            return;
        }
        JTextPane field = editor;
        // 입력칸을 치우는 동안 다시 포커스 이벤트가 와도 두 번 처리하지 않도록 먼저 비운다.
        editor = null;
        options.setOnChange(null);
        JComponent canvas = (JComponent) field.getParent();
        canvas.remove(field);
        canvas.repaint();

        if (!commit) {
            return;
        }
        String text = field.getText();
        Color color = options.getColor();
        int size = options.getTextSize();
        int style = options.getFontStyle();
        if (editing == null) {
            if (!text.isBlank()) {
                historyManager.executeCommand(
                        new AddObjectCommand(new TextObject(x, y, text, color, size, style).capture(field.getStyledDocument(), client.feature.support.Transform.IDENTITY)));
            }
        } else if (text.isBlank()) {
            // 기존 글자를 모두 지우고 확정하면 텍스트 객체를 삭제한다.
            historyManager.executeCommand(new RemoveObjectCommand(editing));
        } else {
            TextObject edited = editing.withContent(text, editing.getColor(), editing.getSize(), editing.getStyle())
                    .capture(field.getStyledDocument(), editing.transform);
            // 글자도 서식도 그대로면 보내지 않는다 (Undo 기록에 빈 작업이 쌓이지 않도록).
            if (!edited.encode().equals(editing.encode())) {
                historyManager.executeCommand(new EditTextCommand(editing, edited));
            }
        }
        editing = null;
    }
}
