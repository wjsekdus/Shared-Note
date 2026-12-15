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

/**
 * 객체 목록을 그리고, 마우스 입력을 현재 도구에 전달하는 화면 영역.
 * 객체별 그리기 코드는 갖지 않는다. 각 객체의 draw()를 호출할 뿐이다.
 *
 * 무한 캔버스: 객체 좌표는 "캔버스 좌표"로 저장하고, 화면에는 (offsetX, offsetY)만큼 옮겨 그린다.
 * 오른쪽·가운데 버튼 드래그나 마우스 휠로 화면을 옮긴다. 도구에는 캔버스 좌표로 바꾼 마우스 이벤트를 넘기므로
 * 도구는 화면 이동을 몰라도 된다. 단, 입력칸 같은 Swing 부품을 올리는 도구는 toScreen()으로 화면 위치를 구한다.
 */
public class CanvasPanel extends JPanel {

    /** 바탕 점 간격(px). 화면을 옮길 때 움직임이 보이도록 그린다. */
    private static final int GRID_SIZE = 40;
    private static final Color GRID_COLOR = new Color(220, 220, 220);
    /** 휠 한 칸에 옮기는 거리(px). */
    private static final int WHEEL_STEP = 40;

    private final ObjectManager objectManager;
    private final ToolManager toolManager;

    private final ServerConnection connection;
    // 사용자 이름을 기준으로 다른 사용자의 커서 좌표 저장 (캔버스 좌표)
    private final Map<String, Point> remoteCursors = new HashMap<>();

    /** 캔버스 원점(0, 0)이 화면에서 놓인 위치. 화면 좌표 = 캔버스 좌표 + offset. 사용자마다 따로 가진다. */
    private int offsetX;
    private int offsetY;
    /**
     * 한 번에 한 동작만 처리한다: 화면 이동(오른쪽·가운데 버튼) 또는 도구 사용(왼쪽 버튼).
     * 동작을 시작한 버튼을 기억해 두고, 그 버튼을 뗄 때만 끝낸다. 동작 중에 누른 다른 버튼은 무시한다.
     * NOBUTTON 이면 그 동작을 하고 있지 않은 것이다.
     */
    private int panButton = MouseEvent.NOBUTTON;
    private int toolButton = MouseEvent.NOBUTTON;
    private int panLastX;
    private int panLastY;

    /** 마우스가 캔버스 위에 있으면 마지막 화면 좌표. 화면이 움직이면 이 좌표로 커서 위치를 다시 보낸다. */
    private Point pointer;

    public CanvasPanel(ObjectManager objectManager, ToolManager toolManager, ServerConnection connection) {
        this.objectManager = objectManager;
        this.toolManager = toolManager;
        this.connection = connection;
        
        setBackground(Color.WHITE);
        // 도구가 올리는 입력칸(예: 텍스트 입력)을 클릭한 좌표에 그대로 두기 위해 자동 배치를 끈다.
        setLayout(null);

        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                // 이미 화면 이동이나 도구 사용 중이면 새로 누른 버튼은 무시한다 (그리던 선이 끊기지 않도록).
                if (panButton != MouseEvent.NOBUTTON || toolButton != MouseEvent.NOBUTTON) {
                    return;
                }
                if (isPanButton(e)) {
                    panButton = e.getButton();
                    panLastX = e.getX();
                    panLastY = e.getY();
                    setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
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
                // 누른 채 캔버스 밖으로 나가도 드래그 이벤트는 계속 오므로, 캔버스 위일 때만 커서 위치로 기록한다.
                pointer = contains(e.getPoint()) ? e.getPoint() : null;
                if (panButton != MouseEvent.NOBUTTON) {
                    panBy(e.getX() - panLastX, e.getY() - panLastY);
                    panLastX = e.getX();
                    panLastY = e.getY();
                } else if (toolButton != MouseEvent.NOBUTTON) {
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
                    Tool tool = toolManager.getCurrentTool();
                    if (tool != null) {
                        tool.mouseReleased(toCanvas(e));
                        repaint();
                    }
                }
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                // 휠: 위아래 이동, Shift + 휠: 좌우 이동. 휠을 내리면 아래쪽 내용이 보이도록 화면을 위로 옮긴다.
                int amount = (int) Math.round(e.getPreciseWheelRotation() * WHEEL_STEP);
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

    /** 화면 이동에 쓰는 버튼(오른쪽, 가운데)인지. */
    private static boolean isPanButton(MouseEvent e) {
        return e.getButton() == MouseEvent.BUTTON2 || e.getButton() == MouseEvent.BUTTON3;
    }

    /** 화면 좌표 이벤트를 캔버스 좌표 이벤트로 바꾼다. 도구는 이 좌표로 객체를 만들고 찾는다. */
    private MouseEvent toCanvas(MouseEvent e) {
        return new MouseEvent(this, e.getID(), e.getWhen(), e.getModifiersEx(),
                e.getX() - offsetX, e.getY() - offsetY, e.getXOnScreen(), e.getYOnScreen(),
                e.getClickCount(), e.isPopupTrigger(), e.getButton());
    }

    /** 캔버스 좌표를 이 화면 영역 안의 좌표로 바꾼다. 도구가 입력칸 같은 Swing 부품을 놓을 때 쓴다. */
    public Point toScreen(int canvasX, int canvasY) {
        return new Point(canvasX + offsetX, canvasY + offsetY);
    }

    /** 화면을 (dx, dy)만큼 옮긴다. 도구가 올려 둔 입력칸(텍스트·표·캘린더)도 함께 옮긴다. */
    private void panBy(int dx, int dy) {
        if (dx == 0 && dy == 0) {
            return;
        }
        offsetX += dx;
        offsetY += dy;
        for (Component child : getComponents()) {
            child.setLocation(child.getX() + dx, child.getY() + dy);
        }
        // 마우스가 가만히 있어도 그 아래 캔버스 위치는 바뀌었으므로 다른 사용자에게 다시 알린다.
        sendCursorPosition();
        repaint();
    }

    /** 캔버스 원점이 다시 왼쪽 위에 오도록 처음 화면으로 돌아간다. */
    public void resetView() {
        panBy(-offsetX, -offsetY);
    }

    @Override
    // 객체들에게 그리기를 요청하는 역할. 실제 그림 그리기는 CavasObject 구현 클래스 draw()
    protected void paintComponent(Graphics g) {
    	// repaint() 가 요청되가나 창 크기가 변경되면 Swing이 호출
        super.paintComponent(g);
        drawGrid(g);
        // 객체·미리보기·커서는 캔버스 좌표로 되어 있으므로, 화면 이동량만큼 옮긴 Graphics 로 그린다.
        Graphics2D world = (Graphics2D) g.create();
        world.translate(offsetX, offsetY);
        // 현재 캔버스에 존재하는 객체 가져오기
        List<CanvasObject> objects = objectManager.getObjects();
        for (CanvasObject object : objects) {
            // 객체마다 Graphics 복사본을 넘겨, 한 객체가 바꾼 색·선 굵기가 다음 객체에 번지지 않게 한다.
        	// 예) 색상 빨간색 선택 후 다음 그리기 -> 빨간색 으로 출력되는 문제 차단
            Graphics2D g2 = (Graphics2D) world.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            object.draw(g2);
            // 리소스 정리
            g2.dispose();
        }
        // 현재 도구의 임시 모습(예: 펜으로 그리는 중인 선)을 객체들 위에 그린다.
        Tool tool = toolManager.getCurrentTool();
        if (tool != null) {
            Graphics2D g2 = (Graphics2D) world.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            tool.drawPreview(g2);
            g2.dispose();
        }
        // 테스트 확인용: 현재 ObjectManager에 저장된 객체 수와 화면 왼쪽 위의 캔버스 좌표
        g.setColor(Color.GRAY);
        g.drawString("객체 수: " + objects.size()
                + "    화면 위치: (" + (-offsetX) + ", " + (-offsetY) + ")"
                + "    오른쪽 버튼 드래그 / 휠: 화면 이동", 10, getHeight() - 10);

        // 다른 사용자들의 커서 그리기
        for (Map.Entry<String, Point> entry : remoteCursors.entrySet()) {
            String userName = entry.getKey();
            Point point = entry.getValue();

            Graphics2D g2 = (Graphics2D) world.create();

            // 사용자 이름에 따라 커서 색상 결정
            Color cursorColor = Color.getHSBColor(
                (userName.hashCode() & 0x7fffffff) % 360 / 360f,
                0.8f,
                0.8f
            );

            g2.setColor(cursorColor);

            // 커서 위치에 원 표시
            g2.fillOval(point.x - 5, point.y - 5, 10, 10);

            // 커서 테두리
            g2.setColor(Color.BLACK);
            g2.drawOval(point.x - 5, point.y - 5, 10, 10);

            // 커서 옆에 사용자 이름 표시
            g2.setColor(cursorColor);
            g2.drawString(userName, point.x + 10, point.y - 10);

            g2.dispose();
        }
        world.dispose();
    }

    /** 화면 이동과 함께 움직이는 바탕 점. 객체가 없는 곳에서도 화면이 옮겨지는 것이 보이게 한다. */
    private void drawGrid(Graphics g) {
        g.setColor(GRID_COLOR);
        for (int x = Math.floorMod(offsetX, GRID_SIZE); x < getWidth(); x += GRID_SIZE) {
            for (int y = Math.floorMod(offsetY, GRID_SIZE); y < getHeight(); y += GRID_SIZE) {
                g.fillRect(x, y, 2, 2);
            }
        }
    }

    // 커서 좌표 전송 (화면마다 이동량이 다르므로 캔버스 좌표로 보낸다). 마우스가 캔버스 밖이면 보내지 않는다.
    private void sendCursorPosition() {
        if (pointer != null) {
            connection.send(Message.cursorMove(pointer.x - offsetX, pointer.y - offsetY));
        }
    }
    // 다른 사용자 커서 위치 갱신
    public void updateRemoteCursor(String userName, int x, int y) {
        remoteCursors.put(userName, new Point(x, y));
        repaint();
    }
    // 사용자 커서 제거
    public void removeRemoteCursor(String userName) {
        remoteCursors.remove(userName);
        repaint();
    }

    // 특정 사용자의 커서 위치로 화면 이동
    public void moveToRemoteCursor(String userName) {
        Point point = remoteCursors.get(userName);

        
        if (point == null) {  // 아직 커서 위치를 받은 적이 없다면 
            return;  // 이동하지 않음
        }
        // 상대방 커서가 현재 화면에서 어디에 있는지 계산
        int screenX = point.x + offsetX;
        int screenY = point.y + offsetY;
        // 상대방 커서가 화면 중앙에 오도록 이동량 계산
        int dx = getWidth() / 2 - screenX;
        int dy = getHeight() / 2 - screenY;

        panBy(dx, dy);
    }
}
