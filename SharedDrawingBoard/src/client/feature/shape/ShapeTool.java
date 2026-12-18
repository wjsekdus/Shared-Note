package client.feature.shape;

import client.core.*;
import client.feature.support.Transform;
import common.Tool;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.util.*;

final class ShapeTool implements Tool {
    private final HistoryManager history;
    private final ObjectManager objects;
    private final ShapeOptionsPanel options;
    private final Set<String> erased = new HashSet<>();
    private Point start;
    private String drawingId;
    private ShapeObject preview;
    private final client.feature.support.RotationDrag rotation = new client.feature.support.RotationDrag();
    private boolean erasing;

    ShapeTool(HistoryManager history, ObjectManager objects, ShapeOptionsPanel options) {
        this.history = history;
        this.objects = objects;
        this.options = options;
    }

    private ShapeObject find(Point p) {
        var list = objects.getObjects();
        for (int i = list.size() - 1; i >= 0; i--)
            if (list.get(i) instanceof ShapeObject s && s.contains(p.x, p.y)) return s;
        return null;
    }

    private void erase(Point p) {
        ShapeObject target = find(p);
        if (target != null && erased.add(target.getId()))
            history.executeCommand(new RemoveObjectCommand(target));
    }

    public void mousePressed(MouseEvent e) {
        erasing = options.erase.isSelected();
        if (erasing) {
            erased.clear();
            erase(e.getPoint());
        } else if (options.transform.isSelected() || options.scale.isSelected()) {
            ShapeObject target = find(e.getPoint());
            if (target == null) return;
            if (options.transform.isSelected()) {
                rotation.begin(target, target.center(), e);
                return;
            }
            Transform next = target.transform.editSize(options);
            if (next != null && !next.equals(target.transform))
                history.executeCommand(new EditShapeCommand(target, target.transformed(next)));
        } else {
            start = e.getPoint();
            drawingId = UUID.randomUUID().toString();
        }
    }

    public void mouseDragged(MouseEvent e) {
        if (rotation.drag(e)) return;
        if (erasing) erase(e.getPoint());
        if (start == null) return;
        preview = new ShapeObject(drawingId, options.kind, start.x, start.y,
                e.getX() - start.x, e.getY() - start.y, (int) options.width.getValue(),
                options.color.getBackground(), Transform.IDENTITY);
    }

    public void mouseReleased(MouseEvent e) {
        var turn = rotation.finish(e);
        if (turn != null) {
            if (objects.getObjectById(turn.id()) instanceof ShapeObject current) {
                history.executeCommand(new EditShapeCommand(current, current.turned(turn.degrees())));
            }
            return;
        }
        erasing = false;
        if (start != null && !start.equals(e.getPoint())) {
            mouseDragged(e);
            history.executeCommand(new AddObjectCommand(preview));
        }
        preview = null;
        start = null;
    }

    public void drawPreview(Graphics2D g) {
        rotation.preview(g);
        if (preview != null) preview.draw(g);
    }
}
