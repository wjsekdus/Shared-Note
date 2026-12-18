package client.feature.support;

import common.CanvasObject;
import java.awt.*;
import java.awt.event.MouseEvent;

/** 드래그 중에는 원본을 건드리지 않고 놓을 때 한 번만 수정한다. */
public final class MoveDrag {
    private CanvasObject target;
    private Point start;
    private int dx, dy;

    public void begin(CanvasObject selected, MouseEvent event) {
        target = selected;
        start = event.getPoint();
        dx = dy = 0;
    }

    public boolean drag(MouseEvent event) {
        if (target == null) return false;
        dx = event.getX() - start.x;
        dy = event.getY() - start.y;
        return true;
    }

    public void preview(Graphics2D source) {
        if (target == null || (dx == 0 && dy == 0)) return;
        Graphics2D g = (Graphics2D) source.create();
        g.translate(dx, dy);
        g.setComposite(AlphaComposite.SrcOver.derive(0.65f));
        target.draw(g);
        g.dispose();
    }

    public record Change(String id, int dx, int dy) {}

    public Change finish(MouseEvent event) {
        if (!drag(event)) return null;
        String id = target.getId();
        target = null;
        return dx == 0 && dy == 0 ? null : new Change(id, dx, dy);
    }
}
