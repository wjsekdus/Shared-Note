package client.feature.table;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.border.MatteBorder;
import javax.swing.event.TableModelEvent;
import javax.swing.table.DefaultTableModel;

import client.core.AddObjectCommand;
import client.core.HistoryManager;
import client.core.ObjectManager;
import client.core.RemoveObjectCommand;
import client.ui.CanvasPanel;
import common.CanvasObject;
import common.Tool;

/**
 * 빈 곳을 클릭하면 그 위치에 새 표를 만들고, 기존 표를 클릭하면 표 위에 JTable 을 겹쳐 띄워 칸을 고친다.
 * 칸 수정, 행/열 추가·삭제는 확정하는 순간마다 Command 하나로 서버에 보낸다(하나가 Undo 한 단계).
 * Esc, 표 밖 캔버스 클릭, 표·설정 영역 밖으로 포커스 이동 시 편집 표를 닫는다.
 * 지우개 모드에서는 클릭하거나 드래그로 지나간 표만 통째로 지운다.
 */
public class TableTool implements Tool {

    private final HistoryManager historyManager;
    private final ObjectManager objectManager;
    private final TableOptionsPanel options;
    /** 표 수정을 하나씩 순서대로 보내는 줄. 편집 창이 닫혀도 남아야 하므로 TableFeature 가 가진다. */
    private final TableEditQueue editQueue;

    /** 편집 표를 올린 캔버스. 캔버스 좌표를 화면 위치로 바꿀 때 쓴다. */
    private CanvasPanel canvas;
    /** 지금 열려 있는 편집용 표. 없으면 null. */
    private JTable editor;
    /** 편집 중인 표의 ID. 다른 사용자가 고치면 객체가 통째로 바뀌므로 객체 대신 ID 로 추적한다. */
    private String editingId;
    /** 화면 표를 내용에 맞추는 중이면 true. 이때 일어나는 모델 변화는 서버로 보내지 않는다. */
    private boolean syncing;
    /** 닫는 중이면 true. 닫는 도중 다시 닫기가 불리는 것을 막는다. */
    private boolean closing;
    /** 편집 창이 보여 주는 표. 내가 고친 값이 서버에 반영되기 전에도 바로 보이도록 내 수정만 얹어 둔다. */
    private TableObject view;
    /** 크기 조절 손잡이의 한 변(픽셀). */
    private static final int HANDLE_SIZE = 8;

    /** 크기 조절 드래그 중인 표의 ID. 아니면 null. */
    private String resizingId;
    /** 크기 조절 중 보여 줄 새 윤곽(드래그 중인 표 모습). */
    private TableObject resizePreview;
    /** 누른 지점이 표 오른쪽 아래 모서리에서 떨어진 거리. */
    private int grabDx;
    private int grabDy;
    /** 지우개 모드로 누르고 있는 중이면 true. */
    private final client.feature.support.MoveDrag move = new client.feature.support.MoveDrag();
    private final client.feature.support.RotationDrag rotation = new client.feature.support.RotationDrag();
    private boolean erasing;
    /** 이번 드래그에서 이미 삭제를 요청한 표 ID. */
    private final Set<String> erasedIds = new HashSet<>();

    /** 표나 표 설정 영역 밖으로 포커스가 옮겨가면(다른 도구 버튼 포함) 편집 표를 닫는다. */
    private final PropertyChangeListener focusListener = this::onFocusOwnerChanged;

    /** 도구가 바뀌어 설정 영역이 화면에서 사라지면(포커스 이동 없이도) 편집 표를 닫는다. */
    private final HierarchyListener optionsListener = this::onOptionsHierarchyChanged;

    private void onFocusOwnerChanged(PropertyChangeEvent ev) {
        Component owner = (Component) ev.getNewValue();
        // owner 가 null 이면 창이 비활성화된 것뿐이므로 유지한다.
        if (editor == null || owner == null
                || SwingUtilities.isDescendingFrom(owner, editor)
                || SwingUtilities.isDescendingFrom(owner, options)
                || SwingUtilities.getWindowAncestor(owner) != SwingUtilities.getWindowAncestor(editor)) {
            return;
        }
        closeEditor(true);
    }

    private void onOptionsHierarchyChanged(HierarchyEvent ev) {
        if ((ev.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && !options.isShowing()) {
            closeEditor(true);
        }
    }

    public TableTool(HistoryManager historyManager, ObjectManager objectManager, TableOptionsPanel options,
            TableEditQueue editQueue) {
        this.historyManager = historyManager;
        this.objectManager = objectManager;
        this.options = options;
        this.editQueue = editQueue;
    }

    @Override
    public void mousePressed(MouseEvent e) {
        // 편집 중에 캔버스를 누르면 편집을 닫고, 이번 클릭으로는 새 표를 열거나 만들지 않는다.
        if (editor != null) {
            closeEditor(true);
            return;
        }
        if (options.move.isSelected()) {
            move.begin(findTableAt(e.getX(), e.getY()), e);
            return;
        }
        if (options.transform.isSelected() || options.format.isSelected() || options.cell.isSelected()) {
            TableObject selected = findTableAt(e.getX(), e.getY());
            if (selected != null) {
                TableObject current = editQueue.optimistic(selected.getId(), selected);
                if (options.format.isSelected()) {
                    TableStyle.edit(options, current, editQueue);
                } else if (options.cell.isSelected()) {
                    var p = current.local(e.getX(), e.getY());
                    int row = Math.floorDiv(p.y - current.getY(), current.getCellHeight());
                    int col = Math.floorDiv(p.x - current.getX(), current.getCellWidth());
                    if (current.hasCell(row, col)) TableStyle.editCell(options, current, editQueue, row, col);
                } else {
                    rotation.begin(current, current.center(), e);
                }
            }
            return;
        }
        erasing = options.isEraserMode();
        if (erasing) {
            erasedIds.clear();
            eraseAt(e.getX(), e.getY());
            return;
        }
        // 손잡이를 누르면 크기 조절을 시작한다(맨 위 표 먼저).
        TableObject handleTable = findHandleAt(e.getX(), e.getY());
        if (handleTable != null) {
            resizingId = handleTable.getId();
            resizePreview = handleTable;
            // 손잡이 어디를 잡았는지 기억해, 누르는 순간 표 크기가 튀지 않게 한다.
            var p = handleTable.local(e.getX(), e.getY());
            grabDx = p.x - (handleTable.getX() + handleTable.getWidth());
            grabDy = p.y - (handleTable.getY() + handleTable.getHeight());
            return;
        }
        TableObject target = findTableAt(e.getX(), e.getY());
        if (target == null) {
            historyManager.executeCommand(new AddObjectCommand(
                    new TableObject(e.getX(), e.getY(), options.getRows(), options.getCols())));
        } else {
            openEditor((CanvasPanel) e.getComponent(), target);
        }
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (rotation.drag(e)) return;
        if (move.drag(e)) return;
        // 지우개 모드에서는 지나가는 표를 지우고, 크기 조절 중에는 새 윤곽을 갱신한다.
        if (erasing) {
            eraseAt(e.getX(), e.getY());
        } else if (resizingId != null) {
            resizePreview = resizedTo(e.getX(), e.getY());
        }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        var turn = rotation.finish(e);
        if (turn != null) {
            editQueue.submit(turn.id(), current -> current.turned(turn.degrees()));
            return;
        }
        var change = move.finish(e);
        if (change != null) {
            editQueue.submit(change.id(), current -> {
                var moved = current.rotated(current.transform);
                moved.move(change.dx(), change.dy());
                return moved;
            });
            return;
        }
        erasing = false;
        if (resizingId == null) {
            return;
        }
        TableObject resized = resizedTo(e.getX(), e.getY());
        String id = resizingId;
        resizingId = null;
        resizePreview = null;
        // 크기가 그대로면 보내지 않는다. 최신 표에는 칸 크기만 적용하므로 다른 사용자의 수정은 남는다.
        if (resized != null && !isSameCellSize(resized, objectManager.getObjectById(id))) {
            int width = resized.getCellWidth();
            int height = resized.getCellHeight();
            editQueue.submit(id, t -> t.withCellSize(width, height));
        }
    }

    /** 크기 조절 중인 표를 포인터가 가리키는 오른쪽 아래 모서리에 맞춘 모습. 표가 사라졌으면 조절을 끝내고 null. */
    private TableObject resizedTo(int px, int py) {
        if (!(objectManager.getObjectById(resizingId) instanceof TableObject table)) {
            resizingId = null;
            resizePreview = null;
            return null;
        }
        var p = table.local(px, py);
        px = p.x;
        py = p.y;
        return table.withCellSize((px - grabDx - table.getX()) / table.getCols(),
                (py - grabDy - table.getY()) / table.getRows());
    }

    private static boolean isSameCellSize(TableObject a, CanvasObject b) {
        return b instanceof TableObject other
                && a.getCellWidth() == other.getCellWidth() && a.getCellHeight() == other.getCellHeight();
    }

    /** 표 오른쪽 아래 모서리 손잡이 영역(표 안쪽). */
    private static Rectangle handleOf(TableObject table) {
        return new Rectangle(table.getX() + table.getWidth() - HANDLE_SIZE,
                table.getY() + table.getHeight() - HANDLE_SIZE, HANDLE_SIZE, HANDLE_SIZE);
    }

    /** (px, py)가 손잡이 위인 맨 위 표. 없으면 null. */
    private TableObject findHandleAt(int px, int py) {
        List<CanvasObject> objects = objectManager.getObjects();
        for (int i = objects.size() - 1; i >= 0; i--) {
            if (objects.get(i) instanceof TableObject table && handleOf(table).contains(table.local(px, py))) {
                return table;
            }
        }
        return null;
    }

    @Override
    public void drawPreview(Graphics2D g) {
        rotation.preview(g);
        move.preview(g);
        if (options.isEraserMode()) {
            return;
        }
        for (CanvasObject object : objectManager.getObjects()) {
            if (object instanceof TableObject table) {
                Rectangle handle = handleOf(table);
                g.setColor(Color.BLUE);
                g.fill(table.transform.matrix(table.getX(), table.getY())
                    .createTransformedShape(new java.awt.Rectangle(handle.x, handle.y, handle.width, handle.height)));
            }
        }
        if (resizePreview != null) {
            g.setColor(Color.BLUE);
            g.draw(resizePreview.transform.matrix(resizePreview.getX(), resizePreview.getY())
                    .createTransformedShape(new java.awt.Rectangle(resizePreview.getX(), resizePreview.getY(), resizePreview.getWidth() - 1,
                    resizePreview.getHeight() - 1)));
        }
    }

    /**
     * (px, py)에서 맨 위에 그려진 표 하나를 통째로 지운다. 다른 종류는 지우지 않는다.
     * 서버 반영 전까지 지운 표가 목록에 남아 있으므로, 이번 드래그에서 요청한 ID 는 다시 보내지 않는다.
     */
    private void eraseAt(int px, int py) {
        TableObject target = findTableAt(px, py);
        if (target != null && erasedIds.add(target.getId())) {
            historyManager.executeCommand(new RemoveObjectCommand(target));
        }
    }

    /** (px, py)에서 맨 위에 그려진 표. 없으면 null. 다른 종류의 객체는 건너뛴다. */
    private TableObject findTableAt(int px, int py) {
        List<CanvasObject> objects = objectManager.getObjects();
        for (int i = objects.size() - 1; i >= 0; i--) {
            if (objects.get(i) instanceof TableObject table && table.contains(px, py)) {
                return table;
            }
        }
        return null;
    }

    /** 표가 그려진 영역과 정확히 겹치게 JTable 을 올린다. */
    private void openEditor(CanvasPanel canvas, TableObject table) {
        this.canvas = canvas;
        JTable grid = new JTable(new DefaultTableModel(table.getRows(), table.getCols()));
        grid.setTableHeader(null);
        table.style.install(grid, () -> view);
        grid.setFont(table.style.font());
        grid.setShowGrid(true);
        grid.setGridColor(table.style.border());
        grid.setBackground(table.style.background());
        // JTable 은 칸의 오른쪽·아래쪽 끝 1px 에 선을 긋는다. 왼쪽·위쪽 바깥선은 테두리로 채워
        // TableObject.draw() 의 선 위치와 똑같이 맞춘다.
        grid.setBorder(new MatteBorder(1, 1, 0, 0, table.style.border()));
        grid.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        // 포커스가 다른 곳으로 가면 입력하던 칸을 먼저 확정한다.
        grid.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        // 기본 Esc 는 칸 입력만 취소하므로, 입력을 버리고 표를 닫도록 바꾼다.
        grid.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke("ESCAPE"), "closeTable");
        grid.getActionMap().put("closeTable", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                closeEditor(false);
            }
        });
        grid.getModel().addTableModelListener(e -> {
            // 닫힌 뒤(editor == null)에 늦게 확정되는 칸은 보내지 않는다.
            if (editor != null && !syncing && e.getType() == TableModelEvent.UPDATE
                    && e.getFirstRow() >= 0 && e.getColumn() >= 0) {
                commitCell(e.getFirstRow(), e.getColumn());
            }
        });

        editor = grid;
        editingId = table.getId();
        // 다시 열 때도 내가 보냈거나 줄에 세운 수정이 보이도록 낙관적 상태로 시작한다.
        showTable(editQueue.optimistic(table.getId(), table));
        options.setOnResize(this::resizeTable);
        options.addHierarchyListener(optionsListener);
        KeyboardFocusManager.getCurrentKeyboardFocusManager()
                .addPropertyChangeListener("permanentFocusOwner", focusListener);

        canvas.add(grid);
        canvas.repaint();
        grid.requestFocusInWindow();
    }

    /** 화면 표의 내용·크기·위치를 table 에 맞춘다. */
    private void showTable(TableObject table) {
        view = table;
        syncing = true;
        DefaultTableModel model = (DefaultTableModel) editor.getModel();
        model.setRowCount(table.getRows());
        model.setColumnCount(table.getCols());
        for (int r = 0; r < table.getRows(); r++) {
            for (int c = 0; c < table.getCols(); c++) {
                model.setValueAt(table.getCell(r, c), r, c);
            }
        }
        editor.setRowHeight(table.getCellHeight());
        for (int c = 0; c < table.getCols(); c++) {
            editor.getColumnModel().getColumn(c).setPreferredWidth(table.getCellWidth());
            editor.getColumnModel().getColumn(c).setWidth(table.getCellWidth());
        }
        // 표 위치는 캔버스 좌표이므로 화면 이동량을 더한 위치에 편집 표를 놓는다.
        Point screen = canvas.toScreen(table.getX(), table.getY());
        editor.setBounds(screen.x, screen.y, table.getWidth(), table.getHeight());
        syncing = false;
        editor.revalidate();
        editor.repaint();
    }

    /**
     * 방금 확정된 칸 하나를 수정 줄에 넣는다. 줄에는 '그 칸을 이 값으로' 라는 변화량만 넣고,
     * 실제로 보낼 때 최신 표에 적용하므로 다른 사용자의 수정은 그대로 남는다.
     */
    private void commitCell(int row, int col) {
        if (managedTable() == null) {
            return;
        }
        Object value = editor.getModel().getValueAt(row, col);
        String text = value == null ? "" : value.toString();
        if (row >= view.getRows() || col >= view.getCols() || text.equals(view.getCell(row, col))) {
            return;
        }
        view = view.withCell(row, col, text);
        // 다른 사용자가 표 크기를 줄여 이 칸이 사라졌다면 보낼 때 건너뛴다.
        editQueue.submit(editingId, t -> row < t.getRows() && col < t.getCols() ? t.withCell(row, col, text) : t);
    }

    /** 행/열 추가·삭제 버튼 동작. 최신 표에 적용해 Command 하나로 보내고, 화면 표도 바로 맞춘다. */
    private void resizeTable(boolean row, boolean add) {
        if (editor == null) {
            return;
        }
        if (editor.isEditing() && !editor.getCellEditor().stopCellEditing()) {
            return;
        }
        if (managedTable() == null) {
            return;
        }
        UnaryOperator<TableObject> change = row
                ? (add ? TableObject::withRowAdded : TableObject::withRowRemoved)
                : (add ? TableObject::withColAdded : TableObject::withColRemoved);
        TableObject resized = change.apply(view);
        // 최대·최소 개수에 걸려 달라진 게 없으면 줄에 넣지 않는다 (Undo 기록에 빈 작업이 쌓이지 않도록).
        if (resized.encode().equals(view.encode())) {
            return;
        }
        editQueue.submit(editingId, change);
        showTable(resized);
    }

    /** 편집 중인 표의 ObjectManager 상의 최신 상태. 다른 사용자가 지웠다면 대기 중인 수정을 버리고 편집을 닫은 뒤 null. */
    private TableObject managedTable() {
        if (objectManager.getObjectById(editingId) instanceof TableObject table) {
            return table;
        }
        editQueue.discard(editingId);
        closeEditor(false);
        return null;
    }

    /**
     * 편집용 표를 닫는다. 칸 수정은 확정될 때마다 보내므로, commit 이면 입력 중인 칸만 먼저 확정한다
     * (확정이 거부되면 열어 둔 채 돌아간다). commit 이 아니면(Esc 등) 입력 중인 칸은 버린다.
     */
    private void closeEditor(boolean commit) {
        if (editor == null || closing) {
            return;
        }
        closing = true;
        try {
            JTable grid = editor;
            if (grid.isEditing()) {
                if (!commit) {
                    grid.getCellEditor().cancelCellEditing();
                } else if (!grid.getCellEditor().stopCellEditing()) {
                    return;
                }
            }
            editor = null;
            editingId = null;
            view = null;
            options.setOnResize(null);
            options.removeHierarchyListener(optionsListener);
            KeyboardFocusManager.getCurrentKeyboardFocusManager()
                    .removePropertyChangeListener("permanentFocusOwner", focusListener);
            JComponent canvas = (JComponent) grid.getParent();
            canvas.remove(grid);
            canvas.repaint();
        } finally {
            closing = false;
        }
    }
}
