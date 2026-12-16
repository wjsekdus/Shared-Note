package client.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JPanel;

import client.core.ObjectManager;
import client.core.ToolManager;
import client.network.ServerConnection;
import common.CanvasObject;
import common.Message;
import common.Tool;

public class CanvasPanel extends JPanel {

    private static final int GRID_SIZE = 40;
    private static final Color GRID_COLOR = new Color(220, 220, 220);
    private static final int WHEEL_STEP = 40;

    private final ObjectManager objectManager;
    private final ToolManager toolManager;
    private final ServerConnection connection;

    private final Map<String, Point> remoteCursors = new HashMap<>();

    private int offsetX;
    private int offsetY;

    private int panButton = MouseEvent.NOBUTTON;
    private int toolButton = MouseEvent.NOBUTTON;

    private int panLastX;
    private int panLastY;

    private Point pointer;

    private boolean drawingAllowed = true;
    
    private final Map<String, Color> cursorColors = new HashMap<>();
    private static final Color[] CURSOR_PALETTE = {
        Color.RED,
        Color.BLUE,
        Color.GREEN,
        Color.MAGENTA,
        Color.ORANGE,
        Color.CYAN,
        Color.PINK,
        Color.YELLOW
    };
    public CanvasPanel(
            ObjectManager objectManager,
            ToolManager toolManager,
            ServerConnection connection) {

        this.objectManager = objectManager;
        this.toolManager = toolManager;
        this.connection = connection;

        setBackground(Color.WHITE);
        setLayout(null);

        MouseAdapter mouseHandler = new MouseAdapter() {

            @Override
            public void mousePressed(MouseEvent e) {

                if (panButton != MouseEvent.NOBUTTON
                        || toolButton != MouseEvent.NOBUTTON) {
                    return;
                }

                if (isPanButton(e)) {
                    panButton = e.getButton();
                    panLastX = e.getX();
                    panLastY = e.getY();

                    setCursor(
                        Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR)
                    );

                    return;
                }

                if (!drawingAllowed) {
                    return;
                }

                toolButton = e.getButton();

                Tool tool = toolManager.getCurrentTool();

                if (tool != null) {
                    tool.mousePressed(toCanvas(e));
                    repaint();
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {

                pointer = contains(e.getPoint()) ? e.getPoint() : null;

                if (panButton != MouseEvent.NOBUTTON) {

                    panBy(
                        e.getX() - panLastX,
                        e.getY() - panLastY
                    );

                    panLastX = e.getX();
                    panLastY = e.getY();

                } else if (toolButton != MouseEvent.NOBUTTON
                        && drawingAllowed) {

                    Tool tool = toolManager.getCurrentTool();

                    if (tool != null) {
                        tool.mouseDragged(toCanvas(e));
                        repaint();
                    }
                }

                sendCursorPosition();
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                pointer = e.getPoint();
                sendCursorPosition();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                pointer = null;
            }

            @Override
            public void mouseReleased(MouseEvent e) {

                if (e.getButton() == panButton) {

                    panButton = MouseEvent.NOBUTTON;
                    setCursor(Cursor.getDefaultCursor());

                } else if (e.getButton() == toolButton) {

                    toolButton = MouseEvent.NOBUTTON;

                    if (drawingAllowed) {
                        Tool tool = toolManager.getCurrentTool();

                        if (tool != null) {
                            tool.mouseReleased(toCanvas(e));
                            repaint();
                        }
                    }
                }
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {

                int amount = (int) Math.round(
                    e.getPreciseWheelRotation() * WHEEL_STEP
                );

                if (e.isShiftDown()) {
                    panBy(-amount, 0);
                } else {
                    panBy(0, -amount);
                }
            }
        };

        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);
        addMouseWheelListener(mouseHandler);
    }

    public void setDrawingAllowed(boolean allowed) {

        drawingAllowed = allowed;

        if (!allowed && toolButton != MouseEvent.NOBUTTON) {
            toolButton = MouseEvent.NOBUTTON;
        }

        repaint();
    }

    private static boolean isPanButton(MouseEvent e) {
        return e.getButton() == MouseEvent.BUTTON2
            || e.getButton() == MouseEvent.BUTTON3;
    }

    private MouseEvent toCanvas(MouseEvent e) {

        return new MouseEvent(
            this,
            e.getID(),
            e.getWhen(),
            e.getModifiersEx(),
            e.getX() - offsetX,
            e.getY() - offsetY,
            e.getXOnScreen(),
            e.getYOnScreen(),
            e.getClickCount(),
            e.isPopupTrigger(),
            e.getButton()
        );
    }

    public Point toScreen(int canvasX, int canvasY) {
        return new Point(canvasX + offsetX, canvasY + offsetY);
    }

    private void panBy(int dx, int dy) {

        if (dx == 0 && dy == 0) {
            return;
        }

        offsetX += dx;
        offsetY += dy;

        for (Component child : getComponents()) {
            child.setLocation(
                child.getX() + dx,
                child.getY() + dy
            );
        }

        sendCursorPosition();
        repaint();
    }

    public void resetView() {
        panBy(-offsetX, -offsetY);
    }

    @Override
    protected void paintComponent(Graphics g) {

        super.paintComponent(g);

        drawGrid(g);

        Graphics2D world = (Graphics2D) g.create();
        world.translate(offsetX, offsetY);

        List<CanvasObject> objects = objectManager.getObjects();

        for (CanvasObject object : objects) {

            Graphics2D g2 = (Graphics2D) world.create();

            g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
            );

            object.draw(g2);
            g2.dispose();
        }

        Tool tool = toolManager.getCurrentTool();

        if (tool != null && drawingAllowed) {

            Graphics2D g2 = (Graphics2D) world.create();

            g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
            );

            tool.drawPreview(g2);
            g2.dispose();
        }

        g.setColor(Color.GRAY);

        g.drawString(
            "객체 수: " + objects.size()
            + "    화면 위치: (" + (-offsetX) + ", " + (-offsetY) + ")"
            + "    오른쪽 버튼 드래그 / 휠: 화면 이동"
            + (drawingAllowed ? "" : "    [그리기 권한 없음]"),
            10,
            getHeight() - 10
        );

        for (Map.Entry<String, Point> entry : remoteCursors.entrySet()) {

            String userName = entry.getKey();
            Point point = entry.getValue();

            Graphics2D g2 = (Graphics2D) world.create();

            Color cursorColor = getCursorColor(userName);

            g2.setColor(cursorColor);
            g2.fillOval(point.x - 5, point.y - 5, 10, 10);

            g2.setColor(Color.BLACK);
            g2.drawOval(point.x - 5, point.y - 5, 10, 10);

            g2.setColor(cursorColor);
            g2.drawString(
                userName,
                point.x + 10,
                point.y - 10
            );

            g2.dispose();
        }

        world.dispose();
    }

    private void drawGrid(Graphics g) {

        g.setColor(GRID_COLOR);

        for (int x = Math.floorMod(offsetX, GRID_SIZE);
                x < getWidth(); x += GRID_SIZE) {

            for (int y = Math.floorMod(offsetY, GRID_SIZE);
                    y < getHeight(); y += GRID_SIZE) {

                g.fillRect(x, y, 2, 2);
            }
        }
    }
    private Color getCursorColor(String userName) {

        return cursorColors.computeIfAbsent(
            userName,
            name -> CURSOR_PALETTE[
                cursorColors.size() % CURSOR_PALETTE.length
            ]
        );
    }
    private void sendCursorPosition() {

        if (pointer != null) {
            connection.send(
                Message.cursorMove(
                    pointer.x - offsetX,
                    pointer.y - offsetY
                )
            );
        }
    }

    public void updateRemoteCursor(
            String userName, int x, int y) {

        remoteCursors.put(userName, new Point(x, y));
        repaint();
    }
    public void removeRemoteCursor(String userName) {
        remoteCursors.remove(userName);
        cursorColors.remove(userName);
        repaint();
    }

    public void moveToRemoteCursor(String userName) {

        Point point = remoteCursors.get(userName);

        if (point == null) {
            return;
        }

        int screenX = point.x + offsetX;
        int screenY = point.y + offsetY;

        int dx = getWidth() / 2 - screenX;
        int dy = getHeight() / 2 - screenY;

        panBy(dx, dy);
    }
}