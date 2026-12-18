package client.feature.support;

import java.awt.*;
import java.awt.geom.AffineTransform;
import javax.swing.*;

/** 객체의 기준점은 고정한다. 그리기와 마우스 판정은 서로 역변환이다. */
public record Transform(int angle, int percent) {
    public static final Transform IDENTITY = new Transform(0, 100);

    public Transform {
        if (angle < -360 || angle > 360 || percent < 10 || percent > 500)
            throw new IllegalArgumentException("변환 범위 초과");
    }

    public AffineTransform matrix(int x, int y) {
        AffineTransform m = AffineTransform.getRotateInstance(Math.toRadians(angle), x, y);
        m.translate(x, y);
        m.scale(percent / 100.0, percent / 100.0);
        m.translate(-x, -y);
        return m;
    }

    public Point local(int x, int y, int px, int py) {
        Point point = new Point(px, py);
        try {
            matrix(x, y).inverseTransform(point, point);
            return point;
        } catch (java.awt.geom.NoninvertibleTransformException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public Transform turned(int delta) {
        return new Transform(Math.floorMod(angle + delta + 180, 360) - 180, percent);
    }

    public java.awt.geom.Point2D center(int x, int y, double width, double height) {
        return matrix(x, y).transform(new java.awt.geom.Point2D.Double(x + width / 2, y + height / 2), null);
    }

    // 좌상단 기준 저장 형식을 유지하면서 회전 전후의 중심을 맞춘다.
    public static void align(common.CanvasObject copy, java.awt.geom.Point2D before, java.awt.geom.Point2D after) {
        copy.move((int) Math.round(before.getX() - after.getX()), (int) Math.round(before.getY() - after.getY()));
    }

    public Transform editSize(Component parent) {
        JSpinner zoom = new JSpinner(new SpinnerNumberModel(percent, 10, 500, 10));
        if (JOptionPane.showConfirmDialog(parent, zoom, "크기 (%)",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return null;
        try {
            zoom.commitEdit();
            return new Transform(angle, (int) zoom.getValue());
        } catch (java.text.ParseException ex) {
            JOptionPane.showMessageDialog(parent, "입력 범위를 확인하세요.");
            return null;
        }
    }
}
