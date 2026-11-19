package client.feature.drawing;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;
import java.util.UUID;

import common.CanvasObject;

/**
 * 펜으로 한 번 누르고 뗄 때까지 그린 선 하나. 점 목록, 색, 굵기를 가진다.
 */
public class StrokeObject implements CanvasObject {

    /** 객체 종류 이름. PenFeature.getObjectType()도 이 값을 쓴다. */
    public static final String TYPE = "stroke";

    /** 선택 판정 때 선 굵기에 더해 주는 여유 픽셀. 가는 선도 클릭하기 쉽게 한다. */
    private static final double HIT_MARGIN = 3;

    private final String id;
    private final int[] xs;
    private final int[] ys;
    private final Color color;
    private final int width;

    /** 새 선을 만든다. ID는 여기서 한 번 정해진다. */
    public StrokeObject(int[] xs, int[] ys, Color color, int width) {
        this(UUID.randomUUID().toString(), xs, ys, color, width);
    }

    /** 서버에서 받은 ID로 같은 선을 다시 만든다. */
    StrokeObject(String id, int[] xs, int[] ys, Color color, int width) {
        if (xs.length == 0 || xs.length != ys.length) {
            throw new IllegalArgumentException("점이 하나 이상 있어야 하고 x, y 개수가 같아야 합니다.");
        }
        this.id = id;
        this.xs = xs.clone();
        this.ys = ys.clone();
        this.color = color;
        this.width = width;
    }

    /** encode() 결과("색RGB,굵기,x1,y1,x2,y2,...")와 ID로 선을 다시 만든다. */
    static StrokeObject decode(String id, String data) {
        String[] parts = data.split(",");
        Color color = new Color(Integer.parseInt(parts[0]));
        int width = Integer.parseInt(parts[1]);
        int count = (parts.length - 2) / 2;
        int[] xs = new int[count];
        int[] ys = new int[count];
        for (int i = 0; i < count; i++) {
            xs[i] = Integer.parseInt(parts[2 + i * 2]);
            ys[i] = Integer.parseInt(parts[3 + i * 2]);
        }
        return new StrokeObject(id, xs, ys, color, width);
    }

    /** 선 그리기. draw()와 PenTool의 미리보기가 같은 모양이 되도록 함께 쓴다. */
    static void drawStroke(Graphics2D g, int[] xs, int[] ys, int count, Color color, int width) {
        g.setColor(color);
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (count == 1) {
            // 클릭만 한 경우: 길이 0인 선을 둥근 끝으로 그리면 점이 찍힌다.
            g.drawLine(xs[0], ys[0], xs[0], ys[0]);
        } else {
            g.drawPolyline(xs, ys, count);
        }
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
        sb.append(color.getRGB()).append(',').append(width);
        for (int i = 0; i < xs.length; i++) {
            sb.append(',').append(xs[i]).append(',').append(ys[i]);
        }
        return sb.toString();
    }

    @Override
    public void draw(Graphics2D g) {
        drawStroke(g, xs, ys, xs.length, color, width);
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
        double limit = width / 2.0 + HIT_MARGIN;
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
