package client.feature.drawing;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.Random;
import java.util.UUID;

import common.CanvasObject;

/**
 * 펜 도구로 한 번 누르고 뗄 때까지 그린 것 하나. 모드에 따라 그리는 방식이 다르다.
 * - 그리기/형광펜/분무기: 마우스가 지나간 점 목록
 * - 직선/사각형/원/삼각형: 누른 점과 뗀 점 두 개 (두 점을 대각선으로 하는 영역에 도형을 그림)
 * 모두 같은 종류("stroke")이므로 펜 지우개가 함께 지운다.
 */
public class StrokeObject implements CanvasObject {

    /** 객체 종류 이름. PenFeature.getObjectType()도 이 값을 쓴다. */
    public static final String TYPE = "stroke";

    /** 형광펜 색의 투명도(0~255). 아래 글자·그림이 비쳐 보이게 한다. */
    static final int HIGHLIGHTER_ALPHA = 90;
    /** 형광펜은 같은 굵기 설정에서도 이 배수만큼 두껍게 그린다. */
    static final int HIGHLIGHTER_WIDTH_SCALE = 4;

    /** 선택 판정 때 선 굵기에 더해 주는 여유 픽셀. 가는 선도 클릭하기 쉽게 한다. */
    private static final double HIT_MARGIN = 3;

    private final String id;
    private final PenMode mode;
    private final int[] xs;
    private final int[] ys;
    private final Color color;
    private final int width;
    /** 분무기 점 배치를 정하는 수. 같은 값이면 모든 화면에서 같은 위치에 점이 찍힌다. 다른 모드는 쓰지 않는다. */
    private final long seed;

    /** 새로 그린 것을 만든다. ID는 여기서 한 번 정해진다. */
    public StrokeObject(PenMode mode, int[] xs, int[] ys, Color color, int width, long seed) {
        this(UUID.randomUUID().toString(), mode, xs, ys, color, width, seed);
    }

    /** 서버에서 받은 ID로 같은 것을 다시 만든다. */
    StrokeObject(String id, PenMode mode, int[] xs, int[] ys, Color color, int width, long seed) {
        if (xs.length == 0 || xs.length != ys.length) {
            throw new IllegalArgumentException("점이 하나 이상 있어야 하고 x, y 개수가 같아야 합니다.");
        }
        if (mode == PenMode.ERASER || (mode.isShape() && xs.length != 2)) {
            throw new IllegalArgumentException("지우개는 객체가 아니고, 도형은 점이 두 개여야 합니다.");
        }
        this.id = id;
        this.mode = mode;
        this.xs = xs.clone();
        this.ys = ys.clone();
        this.color = color;
        this.width = width;
        this.seed = seed;
    }

    /** encode() 결과("모드,색ARGB,굵기,시드,x1,y1,x2,y2,...")와 ID로 다시 만든다. */
    static StrokeObject decode(String id, String data) {
        String[] parts = data.split(",");
        PenMode mode = PenMode.valueOf(parts[0]);
        // 두 번째 인자 true: 형광펜의 투명도(알파)까지 함께 읽는다.
        Color color = new Color(Integer.parseInt(parts[1]), true);
        int width = Integer.parseInt(parts[2]);
        long seed = Long.parseLong(parts[3]);
        int count = (parts.length - 4) / 2;
        int[] xs = new int[count];
        int[] ys = new int[count];
        for (int i = 0; i < count; i++) {
            xs[i] = Integer.parseInt(parts[4 + i * 2]);
            ys[i] = Integer.parseInt(parts[5 + i * 2]);
        }
        return new StrokeObject(id, mode, xs, ys, color, width, seed);
    }

    /** 형광펜용 색: 고른 색에 형광펜 투명도를 입힌다. */
    static Color highlighterColor(Color c) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), HIGHLIGHTER_ALPHA);
    }

    /** 분무기가 점을 뿌리는 반지름. 굵기 설정에 비례한다. */
    private static int sprayRadius(int width) {
        return width * 3;
    }

    /** 그리기. draw()와 PenTool의 미리보기가 같은 모양이 되도록 함께 쓴다. */
    static void drawStroke(Graphics2D g, PenMode mode, int[] xs, int[] ys, int count,
                           Color color, int width, long seed) {
        g.setColor(color);
        if (mode == PenMode.SPRAY) {
            drawSpray(g, xs, ys, count, width, seed);
            return;
        }
        if (mode.isShape()) {
            g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(shapeOf(mode, xs[0], ys[0], xs[1], ys[1]));
            return;
        }
        // 형광펜은 끝이 각진 넓은 띠, 그리기는 끝이 둥근 선. 선 전체를 한 번에 그려서
        // 형광펜이 자기 자신과 겹치는 곳이 더 진해지지 않는다.
        int cap = mode == PenMode.HIGHLIGHTER ? BasicStroke.CAP_SQUARE : BasicStroke.CAP_ROUND;
        g.setStroke(new BasicStroke(width, cap, BasicStroke.JOIN_ROUND));
        if (count == 1) {
            // 클릭만 한 경우: 길이 0인 선을 그리면 끝 모양대로 점이 찍힌다.
            g.drawLine(xs[0], ys[0], xs[0], ys[0]);
        } else {
            g.drawPolyline(xs, ys, count);
        }
    }

    /**
     * 경로를 따라 일정 간격마다 반지름 안에 작은 점을 뿌린다.
     * 점 위치는 seed 로 만든 난수만 쓰므로, 같은 경로·seed 이면 어느 화면에서든 똑같이 찍힌다.
     */
    private static void drawSpray(Graphics2D g, int[] xs, int[] ys, int count, int width, long seed) {
        Random random = new Random(seed);
        int radius = sprayRadius(width);
        int dotsPerSpot = Math.max(4, radius / 2);
        int dotSize = 1 + width / 8;
        // 빠르게 움직여 점 사이가 멀어도 띄엄띄엄 끊기지 않도록, 반지름 절반 간격으로 중간 지점에도 뿌린다.
        double step = Math.max(1, radius / 2.0);
        for (int i = 0; i < count; i++) {
            if (i == 0) {
                sprayAt(g, random, xs[0], ys[0], radius, dotsPerSpot, dotSize);
                continue;
            }
            double length = Math.hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1]);
            int steps = Math.max(1, (int) Math.ceil(length / step));
            for (int s = 1; s <= steps; s++) {
                double t = (double) s / steps;
                double cx = xs[i - 1] + (xs[i] - xs[i - 1]) * t;
                double cy = ys[i - 1] + (ys[i] - ys[i - 1]) * t;
                sprayAt(g, random, cx, cy, radius, dotsPerSpot, dotSize);
            }
        }
    }

    private static void sprayAt(Graphics2D g, Random random, double cx, double cy,
                                int radius, int dots, int dotSize) {
        for (int k = 0; k < dots; k++) {
            double angle = random.nextDouble() * Math.PI * 2;
            // 제곱근을 씌워야 원 안에 고르게 퍼진다 (안 씌우면 가운데에 몰림).
            double distance = radius * Math.sqrt(random.nextDouble());
            int x = (int) Math.round(cx + Math.cos(angle) * distance);
            int y = (int) Math.round(cy + Math.sin(angle) * distance);
            g.fillRect(x, y, dotSize, dotSize);
        }
    }

    /** 두 점을 대각선으로 하는 영역의 도형. 직선은 두 점을 잇는다. 삼각형은 위쪽 가운데가 꼭짓점이다. */
    private static Shape shapeOf(PenMode mode, int x1, int y1, int x2, int y2) {
        int left = Math.min(x1, x2);
        int top = Math.min(y1, y2);
        int w = Math.abs(x2 - x1);
        int h = Math.abs(y2 - y1);
        return switch (mode) {
            case LINE -> new Line2D.Double(x1, y1, x2, y2);
            case RECT -> new Rectangle2D.Double(left, top, w, h);
            case OVAL -> new Ellipse2D.Double(left, top, w, h);
            case TRIANGLE -> {
                Path2D.Double triangle = new Path2D.Double();
                triangle.moveTo(left + w / 2.0, top);
                triangle.lineTo(left + w, top + h);
                triangle.lineTo(left, top + h);
                triangle.closePath();
                yield triangle;
            }
            default -> throw new IllegalArgumentException("도형 모드가 아닙니다: " + mode);
        };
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
        // 숫자만 쉼표로 나열하므로 구분자가 데이터에 섞일 일이 없다.
        StringBuilder sb = new StringBuilder();
        sb.append(mode.name()).append(',').append(color.getRGB()).append(',').append(width)
                .append(',').append(seed);
        for (int i = 0; i < xs.length; i++) {
            sb.append(',').append(xs[i]).append(',').append(ys[i]);
        }
        return sb.toString();
    }

    @Override
    public void draw(Graphics2D g) {
        drawStroke(g, mode, xs, ys, xs.length, color, width, seed);
    }

    @Override
    public void move(int dx, int dy) {
        for (int i = 0; i < xs.length; i++) {
            xs[i] += dx;
            ys[i] += dy;
        }
    }

    @Override
    public boolean contains(int px, int py) {
        if (mode.isShape()) {
            // 도형은 안쪽이 아니라 테두리 선 근처만 객체로 본다 (안쪽은 비어 있으므로).
            Shape outline = new BasicStroke((float) (width + HIT_MARGIN * 2))
                    .createStrokedShape(shapeOf(mode, xs[0], ys[0], xs[1], ys[1]));
            return outline.contains(px, py);
        }
        double limit = (mode == PenMode.SPRAY ? sprayRadius(width) : width / 2.0) + HIT_MARGIN;
        if (xs.length == 1) {
            return Math.hypot(px - xs[0], py - ys[0]) <= limit;
        }
        for (int i = 1; i < xs.length; i++) {
            if (Line2D.ptSegDist(xs[i - 1], ys[i - 1], xs[i], ys[i], px, py) <= limit) {
                return true;
            }
        }
        return false;
    }
}
