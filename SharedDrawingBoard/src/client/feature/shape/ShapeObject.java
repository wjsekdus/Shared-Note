package client.feature.shape;

import client.feature.support.Transform;
import common.CanvasObject;
import java.awt.*;
import java.awt.geom.*;

final class ShapeObject implements CanvasObject {
    static final String TYPE = "shape";
    enum Kind { LINE, RECT, OVAL, TRIANGLE }

    private final String id;
    private final Kind kind;
    private int x, y;
    private final int dx, dy, width;
    private final Color color;
    final Transform transform;

    ShapeObject(String id, Kind kind, int x, int y, int dx, int dy, int width, Color color, Transform transform) {
        this.id = id;
        this.kind = kind;
        this.x = x;
        this.y = y;
        this.dx = dx;
        this.dy = dy;
        this.width = width;
        this.color = color;
        this.transform = transform;
    }

    ShapeObject transformed(Transform next) {
        return new ShapeObject(id, kind, x, y, dx, dy, width, color, next);
    }

    public String getId() { return id; }
    public String getType() { return TYPE; }
    public void move(int dx, int dy) { x += dx; y += dy; }

    public String encode() {
        return kind + "," + x + "," + y + "," + dx + "," + dy + "," + width + ","
                + color.getRGB() + "," + transform.angle() + "," + transform.percent();
    }

    static ShapeObject decode(String id, String data) {
        String[] p = data.split(",");
        return new ShapeObject(id, Kind.valueOf(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]),
                Integer.parseInt(p[3]), Integer.parseInt(p[4]), Integer.parseInt(p[5]),
                new Color(Integer.parseInt(p[6]), true), new Transform(Integer.parseInt(p[7]), Integer.parseInt(p[8])));
    }

    private Shape shape() {
        return transform.matrix(x + dx / 2, y + dy / 2)
                .createTransformedShape(shapeOf(kind, x, y, x + dx, y + dy));
    }

    public void draw(Graphics2D g) {
        g.setColor(color);
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(shape());
    }

    public boolean contains(int px, int py) {
        Shape shape = shape();
        return shape.contains(px, py) || new BasicStroke(width + 6).createStrokedShape(shape).contains(px, py);
    }

    /** 두 점을 대각선으로 하는 영역의 도형. 직선은 두 점을 잇는다. 삼각형은 위쪽 가운데가 꼭짓점이다. */
    private static Shape shapeOf(Kind mode, int x1, int y1, int x2, int y2) {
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


    java.awt.geom.Point2D center() {
        return new Point(x + dx / 2, y + dy / 2);
    }

    ShapeObject turned(int delta) {
        var copy = transformed(transform.turned(delta));
        return copy;
    }
}
