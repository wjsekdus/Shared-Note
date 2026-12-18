package client.feature.calendar;

import client.feature.support.Transform;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import common.CanvasObject;

/**
 * 캔버스 위의 한 달 달력. 왼쪽 위 위치, 표시하는 달, 날짜별 일정 글자를 가진다.
 * 일정은 연·월·일 전체 날짜가 키라서, 표시하는 달을 바꿔도 일정이 다른 날짜로 옮겨 가지 않는다.
 * 일정이나 달을 바꿀 때는 같은 ID의 새 객체를 만들어(withEntry / withMonth) 수정 작업에 쓴다.
 */
public class CalendarObject implements CanvasObject {

    /** 객체 종류 이름. CalendarFeature.getObjectType()도 이 값을 쓴다. */
    public static final String TYPE = "calendar";

    /** 달 encode/decode 에 같이 쓰는 형식. YearMonth.toString() 은 10000년 이후에 parse 가 거부하는 글자를 만든다. */
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("uuuu-MM");

    /** 새 달력의 날짜 칸 크기. 칸 크기는 달력마다 따로 가지며 아래 범위 안이어야 한다. */
    private static final int DEFAULT_CELL_W = 84;
    private static final int DEFAULT_CELL_H = 60;
    static final int MIN_CELL_W = 40;
    static final int MAX_CELL_W = 300;
    static final int MIN_CELL_H = 30;
    static final int MAX_CELL_H = 200;
    /** 크기 조절 손잡이(오른쪽 아래 모서리 안쪽 정사각형)의 한 변. */
    static final int HANDLE_SIZE = 8;
    private static final int TITLE_H = 28;
    private static final int HEADER_H = 20;
    private static final String[] WEEKDAYS = { "일", "월", "화", "수", "목", "금", "토" };
    private static final Color SUNDAY = new Color(200, 40, 40);
    private static final Color SATURDAY = new Color(40, 80, 200);

    private final String id;
    private int x;
    private int y;
    private final YearMonth month;
    /** 날짜 한 칸의 가로·세로 크기. */
    private final int cellW;
    private final int cellH;
    /** 날짜 → 일정 글자. 비어 있는 글자는 넣지 않는다. 날짜순으로 정렬해 encode 결과가 항상 같게 한다. */
    private final Map<LocalDate, String> entries;

    /** 새 달력을 만든다. ID는 여기서 한 번 정해진다. */
    public CalendarObject(int x, int y, YearMonth month) {
        this(UUID.randomUUID().toString(), x, y, month, DEFAULT_CELL_W, DEFAULT_CELL_H, Map.of());
    }

    /** 서버에서 받은 ID로 같은 달력을 다시 만든다. 수정할 때도 원래 ID를 그대로 쓴다. */
    private CalendarObject(String id, int x, int y, YearMonth month, int cellW, int cellH,
            Map<LocalDate, String> entries) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.month = month;
        this.cellW = cellW;
        this.cellH = cellH;
        this.entries = Collections.unmodifiableMap(new TreeMap<>(entries));
    }

    /** encode() 결과("x,y,yyyy-MM,칸너비,칸높이,날짜:Base64일정;날짜:Base64일정")와 ID로 달력을 다시 만든다. */
    static CalendarObject decode(String id, String data) {
        String[] parts = data.split(",", -1);
        if (parts.length != 6 && parts.length != 7) {
            throw new IllegalArgumentException("달력 데이터 형식이 올바르지 않습니다: " + data);
        }
        int x = Integer.parseInt(parts[0]);
        int y = Integer.parseInt(parts[1]);
        YearMonth month = YearMonth.parse(parts[2], MONTH_FORMAT);
        int cellW = Integer.parseInt(parts[3]);
        int cellH = Integer.parseInt(parts[4]);
        if (cellW < MIN_CELL_W || cellW > MAX_CELL_W || cellH < MIN_CELL_H || cellH > MAX_CELL_H) {
            throw new IllegalArgumentException("달력 칸 크기가 범위를 벗어났습니다: " + cellW + "x" + cellH);
        }
        Map<LocalDate, String> entries = new TreeMap<>();
        if (!parts[5].isEmpty()) {
            for (String item : parts[5].split(";")) {
                String[] pair = item.split(":", -1);
                entries.put(LocalDate.parse(pair[0]),
                        new String(Base64.getDecoder().decode(pair[1]), StandardCharsets.UTF_8));
            }
        }
        var result = new CalendarObject(id, x, y, month, cellW, cellH, entries);
        if (parts.length > 6) {
            result.transform = new Transform(Integer.parseInt(parts[6]), 100);

        }
        return result;
    }

    /** 같은 ID·위치·다른 날짜 일정을 유지하고 한 날짜의 일정만 바꾼 달력. 글자가 비어 있으면 그 날짜 일정을 지운다. */
    CalendarObject withEntry(LocalDate date, String text) {
        Map<LocalDate, String> changed = new TreeMap<>(entries);
        if (text.isEmpty()) {
            changed.remove(date);
        } else {
            changed.put(date, text);
        }
        return copy(new CalendarObject(id, x, y, month, cellW, cellH, changed), transform);
    }

    /** 같은 ID·위치·일정을 유지하고 표시하는 달만 바꾼 달력. */
    CalendarObject withMonth(YearMonth newMonth) {
        return copy(new CalendarObject(id, x, y, newMonth, cellW, cellH, entries), transform);
    }

    /** 같은 ID·위치·일정·달을 유지하고 칸 크기만 바꾼 달력. 범위 밖 값은 범위 안으로 맞춘다. */
    CalendarObject withCellSize(int newW, int newH) {
        return copy(new CalendarObject(id, x, y, month, clamp(newW, MIN_CELL_W, MAX_CELL_W),
                clamp(newH, MIN_CELL_H, MAX_CELL_H), entries), transform);
    }

    /** 오른쪽 아래 모서리를 캔버스 좌표 (px, py)로 끌었을 때의 달력. 전체 크기에서 칸 크기를 거꾸로 구한다. */
    CalendarObject withCornerAt(int px, int py) {
        int w = Math.round((px - x) / 7f);
        int h = Math.round((py - y - TITLE_H - HEADER_H) / (float) rows());
        return withCellSize(w, h);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    int getCellW() {
        return cellW;
    }

    int getCellH() {
        return cellH;
    }

    /** (px, py)가 오른쪽 아래 크기 조절 손잡이 위인지. */
    boolean handleContains(int px, int py) {
        var p = local(px, py);
        px = p.x;
        py = p.y;
        return px >= x + width() - HANDLE_SIZE && px <= x + width()
                && py >= y + height() - HANDLE_SIZE && py <= y + height();
    }

    /** 크기 조절 손잡이 왼쪽 위 좌표(캔버스 좌표). */
    int handleX() {
        return x + width() - HANDLE_SIZE;
    }

    int handleY() {
        return y + height() - HANDLE_SIZE;
    }

    int getWidth() {
        return width();
    }

    int getHeight() {
        return height();
    }

    YearMonth getMonth() {
        return month;
    }

    int getX() {
        return x;
    }

    int getY() {
        return y;
    }

    /** 날짜의 일정 글자. 없으면 null. */
    String getEntry(LocalDate date) {
        return entries.get(date);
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
        // 일정 글자에는 쉼표·줄바꿈이 들어갈 수 있으므로 Base64(쉼표·세미콜론·콜론 없음)로 바꿔 넣는다.
        StringBuilder items = new StringBuilder();
        for (Map.Entry<LocalDate, String> entry : entries.entrySet()) {
            if (items.length() > 0) {
                items.append(';');
            }
            items.append(entry.getKey()).append(':')
                    .append(Base64.getEncoder().encodeToString(entry.getValue().getBytes(StandardCharsets.UTF_8)));
        }
        return x + "," + y + "," + MONTH_FORMAT.format(month) + "," + cellW + "," + cellH + "," + items + "," + transform.angle();
    }

    /** 이 달의 날짜 칸 줄 수 (4~6). 일요일 시작 기준. */
    private int rows() {
        int offset = month.atDay(1).getDayOfWeek().getValue() % 7;
        return (offset + month.lengthOfMonth() + 6) / 7;
    }

    private int width() {
        return cellW * 7;
    }

    private int height() {
        return TITLE_H + HEADER_H + cellH * rows();
    }

    @Override
    public void draw(Graphics2D source) {
        Graphics2D g = (Graphics2D) source.create();
        g.transform(transform.matrix(x, y));
        try { paint(g); } finally { g.dispose(); }
    }

    Transform transform = Transform.IDENTITY;


    java.awt.Point local(int px, int py) {
        return transform.local(x, y, px, py);
    }

    CalendarObject rotated(Transform rotation) {
        return copy(new CalendarObject(id, x, y, month, cellW, cellH, entries), rotation);
    }

    private CalendarObject copy(CalendarObject result, Transform rotation) {
        result.transform = rotation;

        return result;
    }

    private void paint(Graphics2D g) {
        g.setColor(Color.WHITE);
        g.fillRect(x, y, width(), height());

        Font base = new Font(Font.DIALOG, Font.PLAIN, 12);
        // 제목
        Font titleFont = base.deriveFont(Font.BOLD, 16f);
        g.setFont(titleFont);
        g.setColor(Color.BLACK);
        String title = month.getYear() + "년 " + month.getMonthValue() + "월";
        FontMetrics tm = g.getFontMetrics();
        g.drawString(title, x + (width() - tm.stringWidth(title)) / 2,
                y + (TITLE_H + tm.getAscent() - tm.getDescent()) / 2);

        // 요일 머리글
        g.setFont(base.deriveFont(Font.BOLD));
        FontMetrics hm = g.getFontMetrics();
        for (int col = 0; col < 7; col++) {
            g.setColor(col == 0 ? SUNDAY : col == 6 ? SATURDAY : Color.BLACK);
            g.drawString(WEEKDAYS[col], x + col * cellW + (cellW - hm.stringWidth(WEEKDAYS[col])) / 2,
                    y + TITLE_H + (HEADER_H + hm.getAscent() - hm.getDescent()) / 2);
        }

        // 날짜 칸과 일정
        int offset = month.atDay(1).getDayOfWeek().getValue() % 7;
        Font dayFont = base.deriveFont(Font.BOLD);
        Font entryFont = base.deriveFont(11f);
        int gridTop = y + TITLE_H + HEADER_H;
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            int cell = offset + day - 1;
            int col = cell % 7;
            int cx = x + col * cellW;
            int cy = gridTop + (cell / 7) * cellH;
            g.setColor(Color.GRAY);
            g.drawRect(cx, cy, cellW, cellH);

            g.setFont(dayFont);
            g.setColor(col == 0 ? SUNDAY : col == 6 ? SATURDAY : Color.BLACK);
            FontMetrics dm = g.getFontMetrics();
            g.drawString(String.valueOf(day), cx + 4, cy + 1 + dm.getAscent());

            String entry = entries.get(month.atDay(day));
            if (entry != null) {
                // 날짜 숫자 띠 아래부터 칸 아래 안쪽까지가 일정 띠. 띠에 들어가도록 글자 크기를 줄이고 띠 밖은 자른다.
                int bandTop = cy + 1 + dm.getHeight();
                int bandH = cy + cellH - 1 - bandTop;
                float size = 11f;
                FontMetrics em = g.getFontMetrics(entryFont);
                while (size > 6f && em.getHeight() * entry.lines().count() > bandH) {
                    size -= 1f;
                    em = g.getFontMetrics(entryFont.deriveFont(size));
                }
                g.setFont(entryFont.deriveFont(size));
                g.setColor(Color.DARK_GRAY);
                Shape oldClip = g.getClip();
                g.clipRect(cx + 1, bandTop, cellW - 2, Math.max(bandH, 0));
                client.feature.support.CellLines.draw(g, entry, cx + 4, bandTop, cellW - 8, bandH);
                g.setClip(oldClip);
            }
        }
        g.setColor(Color.GRAY);
        g.drawRect(x, y, width(), height());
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
        return px >= x && px <= x + width() && py >= y && py <= y + height();
    }

    java.awt.geom.Point2D center() {
        return transform.center(x, y, getWidth(), getHeight());
    }

    CalendarObject turned(int delta) {
        var copy = rotated(transform.turned(delta));
        Transform.align(copy, center(), copy.center());
        return copy;
    }
}
