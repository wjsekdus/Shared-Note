package client.feature.support;

import common.CanvasObject;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;

/** 시작 방향과 현재 방향의 차이만 적용한다. 서버에는 놓을 때 한 번만 보낸다. */
public final class RotationDrag {
    private CanvasObject target;
    private Point2D center;
    private double start;
    private int degrees;

    public void begin(CanvasObject object, Point2D pivot, MouseEvent event) {
        target = object;
        center = pivot;
        degrees = 0;
        start = center.distance(event.getPoint()) < 2 ? Double.NaN : direction(event);
    }

    private double direction(MouseEvent event) {
        return Math.atan2(event.getY() - center.getY(), event.getX() - center.getX());
    }

    public boolean drag(MouseEvent event) {
        if (target == null) return false;
        if (center.distance(event.getPoint()) < 2) return true;
        double angle = direction(event);
        if (Double.isNaN(start)) start = angle;
        int delta = (int) Math.round(Math.toDegrees(angle - start));
        degrees = Math.floorMod(delta + 180, 360) - 180;
        return true;
    }

    public void preview(Graphics2D source) {
        if (target == null) return;
        Graphics2D g = (Graphics2D) source.create();
        double x = center.getX(), y = center.getY();
        if (degrees != 0) {
            Graphics2D ghost = (Graphics2D) g.create();
            ghost.rotate(Math.toRadians(degrees), x, y);
            ghost.setComposite(AlphaComposite.SrcOver.derive(0.8f));
            target.draw(ghost);
            ghost.dispose();
        }
        g.translate(x, y);
        g.setColor(new Color(30, 92, 190));
        g.fillOval(-4, -4, 8, 8);
        g.fillRoundRect(8, -12, 58, 24, 8, 8);
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.DIALOG, Font.BOLD, 13));
        g.drawString(degrees + "°", 14, 5);
        g.dispose();
    }

    public record Change(String id, int degrees) {}

    public Change finish(MouseEvent event) {
        if (!drag(event)) return null;
        String id = target.getId();
        target = null;
        return degrees == 0 ? null : new Change(id, degrees);
    }
}
