package client.feature.calendar;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.event.ActionEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeListener;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPopupMenu;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import com.github.lgooddatepicker.components.CalendarPanel;
import com.github.lgooddatepicker.components.DatePickerSettings;
import com.github.lgooddatepicker.optionalusertools.CalendarListener;
import com.github.lgooddatepicker.zinternaltools.CalendarSelectionEvent;
import com.github.lgooddatepicker.zinternaltools.HighlightInformation;
import com.github.lgooddatepicker.zinternaltools.YearMonthChangeEvent;

import client.core.AddObjectCommand;
import client.core.HistoryManager;
import client.core.ObjectManager;
import client.core.RemoveObjectCommand;
import common.CanvasObject;
import client.ui.CanvasPanel;
import common.Tool;

/**
 * 빈 곳을 클릭하면 그 자리에 새 달력을 넣고, 기존 달력을 클릭하면 그 위치에 달력 선택 창(CalendarPanel)을 띄운다.
 * 선택 창에서 날짜를 고르면 옆에 그 날짜의 일정 입력칸이 열리고, Ctrl+Enter 로 확정하면 수정 작업 하나를 서버에 보낸다.
 * 선택 창에서 달을 바꾸면 그때마다 달력이 보여 주는 달을 바꾸는 수정 작업을 보낸다.
 * Esc 는 입력 중인 내용을 버리고 닫고, 캔버스의 다른 곳 클릭·다른 도구 선택은 입력 중인 내용을 확정하고 닫는다.
 * 지우개 모드에서는 클릭하거나 드래그로 지나간 달력만 통째로 지운다.
 * 수정은 직접 보내지 않고 CalendarPending 줄에 넣는다. 줄이 달력마다 하나씩, 확인을 받을 때마다
 * 그 시점의 최신 달력에 바뀐 부분만 적용해 보낸다 (다른 사용자의 동시 수정이나 내 앞선 수정을 덮어쓰지 않도록).
 */
public class CalendarTool implements Tool {

    /** 열려 있는 동안 서버 반영(다른 사용자의 수정 포함)을 확인해 표시를 새로 고치는 주기. */
    private static final int POLL_MILLIS = 250;

    private final HistoryManager historyManager;
    private final ObjectManager objectManager;
    private final CalendarOptionsPanel options;
    private final CalendarPending pending;

    /** 열려 있는 달력 선택 창. 없으면 null. */
    private CalendarPanel panel;
    /** 일정을 입력 중인 칸. 없으면 null. */
    private JTextArea entryField;
    /** 입력칸이 가리키는 날짜. */
    private LocalDate entryDate;
    /** 선택 창이 가리키는 달력의 ID. 수정할 때마다 이 ID로 최신 달력을 다시 찾는다. */
    private String editingId;
    /** 선택 창의 강조 표시가 근거로 삼는 달력(최신 + 반영 안 된 내 수정). */
    private CalendarObject view;
    /** 마지막으로 확인한 objectManager 의 달력. 바뀌었는지 비교해 표시를 새로 고친다. */
    private CalendarObject seen;
    /** 라이브러리 표시를 새로 그리는 중이면 true. 이때 오는 날짜/달 이벤트는 사용자 조작이 아니다. */
    private boolean refreshing;
    private PropertyChangeListener focusListener;
    private HierarchyListener optionsListener;
    private Timer pollTimer;
    private final client.feature.support.MoveDrag move = new client.feature.support.MoveDrag();
    private final client.feature.support.RotationDrag rotation = new client.feature.support.RotationDrag();
    private boolean erasing;
    /** 크기 조절 드래그 중인 달력의 ID. 드래그 중이 아니면 null. */
    private String resizeId;
    /** 드래그 중 보여 줄 새 모양. 아직 끌지 않았으면 null. */
    private CalendarObject resizePreview;
    /** 이번 드래그에서 이미 삭제를 요청한 달력 ID. */
    private final Set<String> erasedIds = new HashSet<>();

    public CalendarTool(HistoryManager historyManager, ObjectManager objectManager,
            CalendarOptionsPanel options, CalendarPending pending) {
        this.historyManager = historyManager;
        this.objectManager = objectManager;
        this.options = options;
        this.pending = pending;
    }

    @Override
    public void mousePressed(MouseEvent e) {
        // 선택 창이 열려 있을 때 캔버스를 누르면 지금 입력을 확정하고 닫는다. 이번 클릭으로는 새로 열지 않는다.
        if (panel != null) {
            closePanel(true);
            return;
        }
        if (options.move.isSelected()) {
            move.begin(findCalendarAt(e.getX(), e.getY()), e);
            return;
        }
        if (options.transform.isSelected()) {
            CalendarObject selected = findCalendarAt(e.getX(), e.getY());
            if (selected != null) {
                var current = pending.effective(selected);
                rotation.begin(current, current.center(), e);
            }
            return;
        }
        erasing = options.isEraserMode();
        if (erasing) {
            erasedIds.clear();
            eraseAt(e.getX(), e.getY());
            return;
        }
        // 손잡이를 눌렀으면 크기 조절 드래그를 시작한다(맨 위 달력부터 확인).
        resizeId = findHandleAt(e.getX(), e.getY());
        if (resizeId != null) {
            resizePreview = null;
            return;
        }
        CalendarObject target = findCalendarAt(e.getX(), e.getY());
        if (target == null) {
            historyManager.executeCommand(
                    new AddObjectCommand(new CalendarObject(e.getX(), e.getY(), options.getYearMonth())));
        } else {
            openPanel((CanvasPanel) e.getComponent(), target);
        }
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (rotation.drag(e)) return;
        if (move.drag(e)) return;
        if (erasing) {
            eraseAt(e.getX(), e.getY());
        } else if (resizeId != null) {
            resizePreview = resizedAt(e.getX(), e.getY());
            e.getComponent().repaint();
        }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        var turn = rotation.finish(e);
        if (turn != null) {
            pending.submit(turn.id(), current -> current.turned(turn.degrees()));
            return;
        }
        var change = move.finish(e);
        if (change != null) {
            pending.submit(change.id(), current -> {
                var moved = current.rotated(current.transform);
                moved.move(change.dx(), change.dy());
                return moved;
            });
            return;
        }
        erasing = false;
        if (resizeId == null) {
            return;
        }
        // 끌지 않고 손잡이만 눌렀다 뗀 경우는 크기를 바꾸지 않는다.
        CalendarObject resized = resizePreview == null ? null : resizedAt(e.getX(), e.getY());
        String id = resizeId;
        resizeId = null;
        resizePreview = null;
        e.getComponent().repaint();
        // 크기가 그대로면 보내지 않는다. 한 번 놓을 때 수정 작업 하나만 줄에 넣는다.
        if (resized != null && objectManager.getObjectById(id) instanceof CalendarObject current) {
            CalendarObject base = pending.effective(current);
            if (resized.getCellW() != base.getCellW() || resized.getCellH() != base.getCellH()) {
                pending.submitCellSize(id, resized.getCellW(), resized.getCellH());
            }
        }
    }

    /** 크기 조절 중인 달력의 모서리를 (px, py)로 끌었을 때의 모양. 달력이 지워졌으면 null. */
    private CalendarObject resizedAt(int px, int py) {
        if (objectManager.getObjectById(resizeId) instanceof CalendarObject current) {
            var base = pending.effective(current);
            var p = base.local(px, py);
            return base.withCornerAt(p.x, p.y);
        }
        return null;
    }

    /** (x, y)가 어떤 달력의 크기 조절 손잡이 위면 그 달력 ID. 손잡이는 모두 맨 위에 그려지므로 본문 판정보다 먼저 위쪽 달력부터 확인한다. */
    private String findHandleAt(int px, int py) {
        List<CanvasObject> objects = objectManager.getObjects();
        for (int i = objects.size() - 1; i >= 0; i--) {
            if (objects.get(i) instanceof CalendarObject calendar) {
                if (calendar.handleContains(px, py)) {
                    return calendar.getId();
                }
            }
        }
        return null;
    }

    /** 지우개 모드가 아니면 모든 달력의 오른쪽 아래에 손잡이를 그리고, 끄는 동안에는 새 윤곽도 보여 준다. */
    @Override
    public void drawPreview(Graphics2D g) {
        rotation.preview(g);
        move.preview(g);
        if (options.isEraserMode()) {
            return;
        }
        g.setColor(Color.DARK_GRAY);
        for (CanvasObject object : objectManager.getObjects()) {
            if (object instanceof CalendarObject calendar) {
                g.fill(calendar.transform.matrix(calendar.getX(), calendar.getY())
                    .createTransformedShape(new java.awt.Rectangle(calendar.handleX(), calendar.handleY(),
                        CalendarObject.HANDLE_SIZE, CalendarObject.HANDLE_SIZE)));
            }
        }
        if (resizeId != null && resizePreview != null) {
            g.setColor(Color.BLUE);
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[] { 4f, 4f }, 0f));
            g.draw(resizePreview.transform.matrix(resizePreview.getX(), resizePreview.getY())
                    .createTransformedShape(new java.awt.Rectangle(resizePreview.getX(), resizePreview.getY(),
                    resizePreview.getWidth(), resizePreview.getHeight())));
        }
    }

    /** (x, y)에서 맨 위의 달력 하나를 통째로 지운다. 이번 드래그에서 요청한 ID 는 다시 보내지 않는다. */
    private void eraseAt(int px, int py) {
        CalendarObject target = findCalendarAt(px, py);
        if (target != null && erasedIds.add(target.getId())) {
            historyManager.executeCommand(new RemoveObjectCommand(target));
        }
    }

    /** (x, y)에서 맨 위에 그려진 달력. 없으면 null. 다른 종류의 객체는 건너뛴다. */
    private CalendarObject findCalendarAt(int px, int py) {
        List<CanvasObject> objects = objectManager.getObjects();
        for (int i = objects.size() - 1; i >= 0; i--) {
            if (objects.get(i) instanceof CalendarObject calendar && calendar.contains(px, py)) {
                return calendar;
            }
        }
        return null;
    }

    /** objectManager 에 있는 최신 달력. 이미 지워졌으면 null. */
    private CalendarObject latest() {
        return objectManager.getObjectById(editingId) instanceof CalendarObject calendar ? calendar : null;
    }

    private void openPanel(CanvasPanel canvas, CalendarObject target) {
        editingId = target.getId();
        seen = target;
        view = pending.effective(target);

        // 일정이 있는 날은 색으로 표시하고 마우스를 올리면 일정 글자를 보여 준다.
        // 설정은 CalendarPanel 을 만들기 전에 끝내 둔다.
        DatePickerSettings settings = new DatePickerSettings(Locale.KOREAN);
        settings.setVisibleClearButton(false);
        settings.setHighlightPolicy(date -> {
            // 닫힌 뒤에도 라이브러리가 남은 이벤트로 다시 그릴 수 있으므로 view 가 없으면 강조하지 않는다.
            CalendarObject shown = view;
            String entry = shown == null ? null : shown.getEntry(date);
            return entry == null ? null
                    : new HighlightInformation(new Color(255, 235, 140), Color.BLACK, entry);
        });
        CalendarPanel calendarPanel = new CalendarPanel(settings);
        calendarPanel.setDisplayedYearMonth(view.getMonth());
        // 리스너는 처음 달을 맞춘 뒤에 달아, 열면서 생기는 변화가 수정 작업으로 나가지 않게 한다.
        calendarPanel.addCalendarListener(new CalendarListener() {
            @Override
            public void selectedDateChanged(CalendarSelectionEvent event) {
                if (panel != null && !refreshing && event.getNewDate() != null) {
                    openEntryField(event.getNewDate());
                }
            }

            @Override
            public void yearMonthChanged(YearMonthChangeEvent event) {
                // 라이브러리는 다시 그리는 중에도 이 이벤트를 보내므로 실제로 달이 바뀐 경우만 처리한다.
                if (panel != null && !refreshing && !event.isDuplicate()
                        && !event.getNewYearMonth().equals(event.getOldYearMonth())) {
                    commitMonth(event.getNewYearMonth());
                }
            }
        });
        // 입력칸이든 선택 창 안이든, 창이 포커스를 가진 동안 Esc 로 입력을 버리고 닫는다.
        calendarPanel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "closeCalendar");
        calendarPanel.getActionMap().put("closeCalendar", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                closePanel(false);
            }
        });

        // 캘린더 위치(캔버스 좌표)를 화면 위치로 바꾼 뒤, 화면 밖으로 나가지 않도록 보이는 영역 안으로 옮긴다.
        Dimension size = calendarPanel.getPreferredSize();
        Point screen = canvas.toScreen(target.getX(), target.getY());
        int px = Math.max(0, Math.min(screen.x, canvas.getWidth() - size.width));
        int py = Math.max(0, Math.min(screen.y, canvas.getHeight() - size.height));
        calendarPanel.setBounds(px, py, size.width, size.height);
        panel = calendarPanel;
        canvas.add(calendarPanel);

        // 다른 도구 버튼 등으로 포커스가 옮겨 가면 닫는다. 선택 창·입력칸·설정 영역(날짜 선택기 팝업 포함),
        // 다른 창으로 가는 경우는 계속 연다.
        focusListener = evt -> {
            Component other = (Component) evt.getNewValue();
            if (panel == null || other == null || isInsideOverlay(other)
                    || SwingUtilities.getWindowAncestor(other) != SwingUtilities.getWindowAncestor(canvas)) {
                return;
            }
            closePanel(true);
        };
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addPropertyChangeListener("focusOwner", focusListener);
        // 포커스가 설정 영역에 머문 채 다른 도구로 바뀌면 설정 영역이 화면에서 빠지므로 그때도 닫는다.
        optionsListener = evt -> {
            if ((evt.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && !options.isShowing()) {
                closePanel(true);
            }
        };
        options.addHierarchyListener(optionsListener);
        // 다른 사용자의 수정이 반영되면 강조 표시를 새로 고치고, 달력이 지워졌으면 닫는다.
        pollTimer = new Timer(POLL_MILLIS, e -> poll());
        pollTimer.start();
        canvas.revalidate();
        canvas.repaint();
    }

    /** 포커스가 선택 창, 입력칸, 설정 영역(또는 선택 창에서 띄운 팝업 메뉴) 안에 있으면 true. */
    private boolean isInsideOverlay(Component c) {
        if (SwingUtilities.isDescendingFrom(c, panel) || SwingUtilities.isDescendingFrom(c, options)
                || (entryField != null && SwingUtilities.isDescendingFrom(c, entryField))) {
            return true;
        }
        JPopupMenu popup = (JPopupMenu) SwingUtilities.getAncestorOfClass(JPopupMenu.class, c);
        return popup != null && popup.getInvoker() != null && SwingUtilities.isDescendingFrom(popup.getInvoker(), panel);
    }

    private void poll() {
        CalendarObject current = latest();
        if (current == null) {
            pending.discard(editingId);
            closePanel(false);
        } else if (current != seen || !pending.effective(current).encode().equals(view.encode())) {
            // 객체가 바뀌었거나, 확인/취소 등으로 내 수정이 겹친 결과가 달라졌으면 표시를 새로 고친다.
            seen = current;
            refreshView();
        }
    }

    /** 강조 표시를 최신 달력(+내 반영 안 된 수정) 기준으로 다시 그린다. 이때 생기는 이벤트로는 아무것도 보내지 않는다. */
    private void refreshView() {
        CalendarObject current = latest();
        if (panel == null || current == null) {
            return;
        }
        view = pending.effective(current);
        refreshing = true;
        try {
            panel.drawCalendar();
        } finally {
            refreshing = false;
        }
    }

    /** 날짜의 일정 입력칸을 연다. 이미 다른 날짜 입력 중이었으면 그 내용을 먼저 확정한다. */
    private void openEntryField(LocalDate date) {
        commitEntry();
        CalendarObject current = latest();
        if (current == null) {
            pending.discard(editingId);
            closePanel(false);
            return;
        }
        entryDate = date;
        String entry = pending.effective(current).getEntry(date);
        if (entryField == null) {
            entryField = new JTextArea(4, 20);
            entryField.setLineWrap(true);
            entryField.setWrapStyleWord(true);
            entryField.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(Color.GRAY),
                    BorderFactory.createEmptyBorder(0, 2, 0, 2)));
            entryField.setToolTipText("일정을 입력하고 Ctrl+Enter (비우면 삭제)");
            entryField.registerKeyboardAction(e -> {
                commitEntry();
                removeEntryField();
                refreshView();
            }, javax.swing.KeyStroke.getKeyStroke("ctrl ENTER"), JComponent.WHEN_FOCUSED);
            // 선택 창 아래에 두되, 캔버스 아래로 나가면 선택 창 위에 둔다.
            JComponent canvas = (JComponent) panel.getParent();
            int height = entryField.getPreferredSize().height;
            int y = panel.getY() + panel.getHeight();
            if (y + height > canvas.getHeight()) {
                y = Math.max(0, panel.getY() - height);
            }
            entryField.setBounds(panel.getX(), y, panel.getWidth(), height);
            canvas.add(entryField);
            canvas.setComponentZOrder(entryField, 0);
        }
        entryField.setText(entry == null ? "" : entry);
        entryField.requestFocusInWindow();
        entryField.selectAll();
        panel.getParent().repaint();
    }

    /** 입력칸 내용을 선택된 날짜의 일정으로 확정한다. 바뀐 날짜 하나만 반영하고, 같으면 보내지 않는다. */
    private void commitEntry() {
        if (entryField == null) {
            return;
        }
        CalendarObject current = latest();
        if (current == null) {
            return;
        }
        CalendarObject base = pending.effective(current);
        String text = entryField.getText();
        String old = base.getEntry(entryDate);
        if (text.equals(old == null ? "" : old)) {
            return;
        }
        pending.submitEntry(editingId, entryDate, text);
        refreshView();
    }

    /** 달력이 보여 주는 달을 바꾼다. 같은 달이면 보내지 않고, 달력이 지워졌으면 닫는다. */
    private void commitMonth(YearMonth month) {
        CalendarObject current = latest();
        if (current == null) {
            pending.discard(editingId);
            closePanel(false);
            return;
        }
        CalendarObject base = pending.effective(current);
        if (base.getMonth().equals(month)) {
            return;
        }
        pending.submitMonth(editingId, month);
        view = pending.effective(current);
    }

    private void removeEntryField() {
        if (entryField == null) {
            return;
        }
        JComponent canvas = (JComponent) entryField.getParent();
        canvas.remove(entryField);
        canvas.repaint();
        entryField = null;
        entryDate = null;
    }

    /**
     * 선택 창과 입력칸을 닫고 리스너·타이머를 정리한다. commit 이 true 면 입력 중이던 일정을 확정한다.
     * 닫는 도중 다시 불려도 한 번만 처리한다.
     */
    private void closePanel(boolean commit) {
        if (panel == null) {
            return;
        }
        CalendarPanel closing = panel;
        panel = null;
        pollTimer.stop();
        pollTimer = null;
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removePropertyChangeListener("focusOwner", focusListener);
        focusListener = null;
        options.removeHierarchyListener(optionsListener);
        optionsListener = null;
        if (commit) {
            commitEntry();
        }
        removeEntryField();
        JComponent canvas = (JComponent) closing.getParent();
        canvas.remove(closing);
        canvas.repaint();
        editingId = null;
        view = null;
        seen = null;
    }
}
