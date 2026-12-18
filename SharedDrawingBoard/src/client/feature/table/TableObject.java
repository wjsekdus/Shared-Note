package client.feature.table;

import client.feature.support.Transform;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import common.CanvasObject;

/**
 * 캔버스 위의 표. 왼쪽 위 위치, 표마다 정해지는 칸 크기(모든 칸이 같음), 행×열 셀 내용을 가진다.
 * 내용을 바꾸는 메서드(withXxx)는 같은 ID 의 새 표를 돌려준다.
 */
public class TableObject implements CanvasObject {

    /** 객체 종류 이름. TableFeature.getObjectType()도 이 값을 쓴다. */
    public static final String TYPE = "table";

    /** 행·열 개수의 허용 범위. */
    public static final int MIN_COUNT = 1;
    public static final int MAX_COUNT = 20;

    /** 새 표의 칸 크기(픽셀). */
    public static final int DEFAULT_CELL_WIDTH = 100;
    public static final int DEFAULT_CELL_HEIGHT = 48;
    /** 칸 크기의 허용 범위(픽셀). */
    public static final int MIN_CELL_WIDTH = 30;
    public static final int MAX_CELL_WIDTH = 400;
    public static final int MIN_CELL_HEIGHT = 20;
    public static final int MAX_CELL_HEIGHT = 200;

    /** 칸 글자 글꼴. 편집용 JTable 도 같은 글꼴을 쓴다. */
    static final Font CELL_FONT = new Font(Font.DIALOG, Font.PLAIN, 14);
    /** 칸 안쪽 왼쪽 여백. */
    private static final int PADDING = 4;

    private final String id;
    private int x;
    private int y;
    /** 칸 하나의 크기(픽셀). 편집용 JTable 도 같은 값을 쓴다. */
    private final int cellWidth;
    private final int cellHeight;
    /** cells[행][열]. 바깥에 내주지 않고 항상 복사해서 다룬다. */
    private final String[][] cells;

    /** 빈 칸으로 채운 새 표를 만든다. ID는 여기서 한 번 정해진다. */
    public TableObject(int x, int y, int rows, int cols) {
        this(UUID.randomUUID().toString(), x, y, DEFAULT_CELL_WIDTH, DEFAULT_CELL_HEIGHT, emptyCells(rows, cols));
    }

    /** 서버에서 받은 ID로 같은 표를 다시 만든다. 수정할 때도 원래 ID를 그대로 쓴다. */
    TableObject(String id, int x, int y, int cellWidth, int cellHeight, String[][] cells) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.cellWidth = cellWidth;
        this.cellHeight = cellHeight;
        this.cells = copyOf(cells);
    }

    /**
     * encode() 결과("x,y,칸너비,칸높이,행수,열수,Base64칸,Base64칸,...")와 ID로 표를 다시 만든다.
     * 칸은 행 순서대로 이어 붙이며, 빈 칸은 빈 문자열이다.
     */
    static TableObject decode(String id, String data) {
        String[] parts = data.split(",", -1);
        if (parts.length < 6) {
            throw new IllegalArgumentException("잘못된 표 데이터입니다.");
        }
        int x = Integer.parseInt(parts[0]);
        int y = Integer.parseInt(parts[1]);
        int cellWidth = Integer.parseInt(parts[2]);
        int cellHeight = Integer.parseInt(parts[3]);
        int rows = Integer.parseInt(parts[4]);
        int cols = Integer.parseInt(parts[5]);
        // 신뢰할 수 없는 값으로 큰 배열을 만들지 않도록, 할당 전에 크기와 칸 개수를 검사한다.
        if (cellWidth < MIN_CELL_WIDTH || cellWidth > MAX_CELL_WIDTH
                || cellHeight < MIN_CELL_HEIGHT || cellHeight > MAX_CELL_HEIGHT
                || rows < MIN_COUNT || rows > MAX_COUNT || cols < MIN_COUNT || cols > MAX_COUNT
                || (parts.length != 6 + rows * cols && parts.length != 8 + rows * cols)) {
            throw new IllegalArgumentException("잘못된 표 데이터입니다.");
        }
        String[][] cells = new String[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                String encoded = parts[6 + r * cols + c];
                cells[r][c] = new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
            }
        }
        var result = new TableObject(id, x, y, cellWidth, cellHeight, cells);
        if (parts.length > 6 + rows * cols) {
            result.transform = new Transform(Integer.parseInt(parts[6 + rows * cols]), 100);
            String[] styles = parts[7 + rows * cols].split(";");
            result.style = TableStyle.parse(styles[0]);
            for (int i = 1; i < styles.length; i++) {
                String[] values = styles[i].split(":");
                int key = Integer.parseInt(values[0]);
                if (!result.hasCell(key / MAX_COUNT, key % MAX_COUNT)) throw new IllegalArgumentException();
                if (!values[1].equals("-")) result.inks.put(key, new Color(Integer.parseInt(values[1])));
                if (!values[2].equals("-")) result.fills.put(key, new Color(Integer.parseInt(values[2])));
            }
        }
        return result;
    }

    private static String[][] emptyCells(int rows, int cols) {
        String[][] cells = new String[rows][cols];
        for (String[] row : cells) {
            java.util.Arrays.fill(row, "");
        }
        return cells;
    }

    private static String[][] copyOf(String[][] source) {
        String[][] copy = new String[source.length][];
        for (int r = 0; r < source.length; r++) {
            copy[r] = source[r].clone();
        }
        return copy;
    }

    int getX() {
        return x;
    }

    int getY() {
        return y;
    }

    int getRows() {
        return cells.length;
    }

    int getCols() {
        return cells[0].length;
    }

    String getCell(int row, int col) {
        return cells[row][col];
    }

    int getCellWidth() {
        return cellWidth;
    }

    int getCellHeight() {
        return cellHeight;
    }

    /** 표가 차지하는 너비. 격자선도 모두 이 영역 안에 그려진다. */
    int getWidth() {
        return getCols() * cellWidth;
    }

    int getHeight() {
        return getRows() * cellHeight;
    }

    /** 칸 크기만 바꾼 표. 크기는 허용 범위로 맞춘다. */
    TableObject withCellSize(int width, int height) {
        return copy(new TableObject(id, x, y, clamp(width, MIN_CELL_WIDTH, MAX_CELL_WIDTH),
                clamp(height, MIN_CELL_HEIGHT, MAX_CELL_HEIGHT), cells), transform);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * 격자선 i 번째의 위치(origin 은 표의 x 또는 y). JTable 은 칸의 오른쪽·아래쪽 끝 1px 에 선을 긋고
     * 맨 왼쪽·위쪽 선은 테두리로 따로 긋는다. 편집용 JTable 과 한 픽셀도 어긋나지 않도록 같은 위치를 쓴다.
     */
    private static int line(int origin, int i, int size) {
        return i == 0 ? origin : origin + i * size - 1;
    }

    /** 칸 하나만 바꾼 표. */
    TableObject withCell(int row, int col, String text) {
        String[][] next = copyOf(cells);
        next[row][col] = text;
        return copy(new TableObject(id, x, y, cellWidth, cellHeight, next), transform);
    }

    /** 맨 아래에 빈 행을 더한 표. 이미 최대면 그대로(같은 내용). */
    TableObject withRowAdded() {
        if (getRows() >= MAX_COUNT) {
            return this;
        }
        String[][] next = new String[getRows() + 1][];
        System.arraycopy(copyOf(cells), 0, next, 0, getRows());
        next[getRows()] = emptyCells(1, getCols())[0];
        return copy(new TableObject(id, x, y, cellWidth, cellHeight, next), transform);
    }

    /** 맨 아래 행을 뺀 표. 이미 최소면 그대로. */
    TableObject withRowRemoved() {
        if (getRows() <= MIN_COUNT) {
            return this;
        }
        String[][] next = new String[getRows() - 1][];
        System.arraycopy(copyOf(cells), 0, next, 0, next.length);
        return copy(new TableObject(id, x, y, cellWidth, cellHeight, next), transform);
    }

    /** 맨 오른쪽에 빈 열을 더한 표. 이미 최대면 그대로. */
    TableObject withColAdded() {
        if (getCols() >= MAX_COUNT) {
            return this;
        }
        String[][] next = new String[getRows()][getCols() + 1];
        for (int r = 0; r < getRows(); r++) {
            System.arraycopy(cells[r], 0, next[r], 0, getCols());
            next[r][getCols()] = "";
        }
        return copy(new TableObject(id, x, y, cellWidth, cellHeight, next), transform);
    }

    /** 맨 오른쪽 열을 뺀 표. 이미 최소면 그대로. */
    TableObject withColRemoved() {
        if (getCols() <= MIN_COUNT) {
            return this;
        }
        String[][] next = new String[getRows()][getCols() - 1];
        for (int r = 0; r < getRows(); r++) {
            System.arraycopy(cells[r], 0, next[r], 0, next[r].length);
        }
        return copy(new TableObject(id, x, y, cellWidth, cellHeight, next), transform);
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public String encode() {
        // 칸 글자에는 쉼표·줄바꿈이 들어갈 수 있으므로 칸마다 Base64(쉼표 없음)로 바꿔 넣는다.
        StringBuilder sb = new StringBuilder();
        sb.append(x).append(',').append(y).append(',').append(cellWidth).append(',').append(cellHeight)
                .append(',').append(getRows()).append(',').append(getCols());
        for (String[] row : cells) {
            for (String cell : row) {
                sb.append(',').append(Base64.getEncoder().encodeToString(cell.getBytes(StandardCharsets.UTF_8)));
            }
        }
        sb.append(',').append(transform.angle()).append(',').append(style.encode());
        var keys = new java.util.TreeSet<>(inks.keySet());
        keys.addAll(fills.keySet());
        for (int key : keys) {
            sb.append(';').append(key).append(':').append(inks.containsKey(key) ? inks.get(key).getRGB() : "-")
                    .append(':').append(fills.containsKey(key) ? fills.get(key).getRGB() : "-");
        }
        return sb.toString();
    }

    @Override
    public void draw(Graphics2D source) {
        Graphics2D g = (Graphics2D) source.create();
        g.transform(transform.matrix(x, y));
        try { paint(g); } finally { g.dispose(); }
    }

    Transform transform = Transform.IDENTITY;
    TableStyle style = TableStyle.DEFAULT;
    // 고정 폭 키를 써서 열 개수가 바뀌어도 셀 주소를 유지한다.
    private final java.util.Map<Integer, Color> inks = new java.util.HashMap<>();
    private final java.util.Map<Integer, Color> fills = new java.util.HashMap<>();

    boolean hasCell(int r, int c) {
        return r >= 0 && c >= 0 && r < getRows() && c < getCols();
    }

    Color ink(int r, int c) { return inks.getOrDefault(r * MAX_COUNT + c, style.ink()); }
    Color fill(int r, int c) { return fills.getOrDefault(r * MAX_COUNT + c, style.background()); }

    TableObject withColors(int r, int c, Color ink, Color fill, boolean reset) {
        if (!hasCell(r, c)) return this;
        TableObject result = rotated(transform);
        int key = r * MAX_COUNT + c;
        if (reset) {
            result.inks.remove(key);
            result.fills.remove(key);
        } else {
            if (ink != null) result.inks.put(key, ink);
            if (fill != null) result.fills.put(key, fill);
        }
        return result;
    }

    TableObject styled(TableStyle next, boolean allInk, boolean allFill) {
        TableObject result = rotated(transform);
        result.style = next;
        if (allInk) result.inks.clear();
        if (allFill) result.fills.clear();
        return result;
    }

    java.awt.Point local(int px, int py) {
        return transform.local(x, y, px, py);
    }

    TableObject rotated(Transform rotation) {
        return copy(new TableObject(id, x, y, cellWidth, cellHeight, cells), rotation);
    }

    private TableObject copy(TableObject result, Transform rotation) {
        result.transform = rotation;
        result.style = style;
        inks.forEach((key, color) -> {
            if (result.hasCell(key / MAX_COUNT, key % MAX_COUNT)) result.inks.put(key, color);
        });
        fills.forEach((key, color) -> {
            if (result.hasCell(key / MAX_COUNT, key % MAX_COUNT)) result.fills.put(key, color);
        });
        return result;
    }

    private void paint(Graphics2D g) {
        g.setColor(style.background());
        g.fillRect(x, y, getWidth(), getHeight());

        g.setColor(style.border());
        for (int r = 0; r <= getRows(); r++) {
            g.drawLine(x, line(y, r, cellHeight), x + getWidth() - 1, line(y, r, cellHeight));
        }
        for (int c = 0; c <= getCols(); c++) {
            g.drawLine(line(x, c, cellWidth), y, line(x, c, cellWidth), y + getHeight() - 1);
        }

        g.setFont(style.font());
        g.setColor(style.ink());
        for (int r = 0; r < getRows(); r++) {
            for (int c = 0; c < getCols(); c++) {
                // 칸보다 긴 글자는 칸 경계에서 잘라 옆 칸을 침범하지 않게 한다.
                Graphics2D cellGraphics = (Graphics2D) g.create();
                int cellX = x + c * cellWidth;
                int cellY = y + r * cellHeight;
                int left = line(x, c, cellWidth) + 1;
                int top = line(y, r, cellHeight) + 1;
                cellGraphics.clipRect(left, top, line(x, c + 1, cellWidth) - left, line(y, r + 1, cellHeight) - top);
                cellGraphics.setColor(fill(r, c));
                cellGraphics.fillRect(left, top, cellWidth, cellHeight);
                cellGraphics.setColor(ink(r, c));
                client.feature.support.CellLines.draw(cellGraphics, cells[r][c], cellX + PADDING,
                        cellY + 1, cellWidth - 2 * PADDING, cellHeight - 2);
                cellGraphics.dispose();
            }
        }
    }

    @Override
    public void move(int dx, int dy) {
        x += dx;
        y += dy;
    }

    @Override
    public boolean contains(int px, int py) {
        var p = local(px, py);
        px = p.x;
        py = p.y;
        return px >= x && px < x + getWidth() && py >= y && py < y + getHeight();
    }

    java.awt.geom.Point2D center() {
        return transform.center(x, y, getWidth(), getHeight());
    }

    TableObject turned(int delta) {
        var copy = rotated(transform.turned(delta));
        Transform.align(copy, center(), copy.center());
        return copy;
    }
}
