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

/*
 * 공유 낙서장의 캔버스 화면을 담당하는 패널.
 * 객체 그리기, 도구 입력 처리, 화면 이동, 원격 커서 표시 등의 기능을 제공한다.
 */
public class CanvasPanel extends JPanel {

    // 격자 간격 및 색상
    private common.BoardBackground paper = common.BoardBackground.PLAIN;
    private final Map<String, String> cursorTools = new HashMap<>();
    private String cursorTool;

    public void setPaper(common.BoardBackground next) {
        paper = next;
        setBackground(next == common.BoardBackground.CHALK ? new Color(29, 67, 57) : Color.WHITE);
        repaint();
    }

    public void setCursorTool(String type) {
        cursorTool = type;
        sendCursorPosition();
    }

    // 마우스 휠을 한 번 움직였을 때 화면 이동 거리
    private static final int WHEEL_STEP = 40;

    // 캔버스 객체 및 도구 관리 객체
    private final ObjectManager objectManager;
    private final ToolManager toolManager;

    // 서버와의 통신 객체
    private final ServerConnection connection;

    // 다른 사용자의 이름과 캔버스 커서 좌표를 저장
    private final Map<String, Point> remoteCursors = new HashMap<>();

    // 캔버스의 화면 이동량
    private int offsetX;
    private int offsetY;

    // 화면 이동에 사용하는 마우스 버튼
    private int panButton = MouseEvent.NOBUTTON;

    // 도구 사용에 사용하는 마우스 버튼
    private int toolButton = MouseEvent.NOBUTTON;

    // 화면 이동 중 이전 마우스 좌표
    private int panLastX;
    private int panLastY;

    // 현재 마우스 포인터의 화면 좌표
    private Point pointer;

    // 현재 사용자의 그리기 가능 여부
    private boolean drawingAllowed = true;

    // 사용자별 원격 커서 색상을 저장
    private final Map<String, Color> cursorColors = new HashMap<>();

    // 원격 커서에 사용할 색상 목록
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

    /*
     * 캔버스에 필요한 관리자 객체와 서버 연결 객체를 전달받아 초기화한다.
     *
     * @param objectManager 캔버스 객체 관리 객체
     * @param toolManager   도구 관리 객체
     * @param connection    서버 통신 객체
     */
    public CanvasPanel(
            ObjectManager objectManager,
            ToolManager toolManager,
            ServerConnection connection) {

        this.objectManager = objectManager;
        this.toolManager = toolManager;
        this.connection = connection;

        // 캔버스 배경색을 흰색으로 설정
        setBackground(Color.WHITE);

        // 컴포넌트의 위치를 직접 지정하도록 설정
        setLayout(null);

        // 마우스 이벤트를 처리하는 리스너 생성
        MouseAdapter mouseHandler = new MouseAdapter() {

            // 마우스 버튼을 눌렀을 때
            @Override
            public void mousePressed(MouseEvent e) {

                // 이미 화면 이동 또는 도구 사용 중이면 새로운 입력 무시
                if (panButton != MouseEvent.NOBUTTON
                        || toolButton != MouseEvent.NOBUTTON) {
                    return;
                }

                // 화면 이동 버튼을 누른 경우
                if (isPanButton(e)) {
                    panButton = e.getButton();

                    // 화면 이동을 위한 시작 좌표 저장
                    panLastX = e.getX();
                    panLastY = e.getY();

                    // 화면 이동 커서로 변경
                    setCursor(
                        Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR)
                    );
                    return;
                }

                // 그리기 권한이 없으면 도구 입력 무시
                if (!drawingAllowed) {
                    return;
                }

                // 사용한 마우스 버튼 저장
                toolButton = e.getButton();

                // 현재 선택된 도구 가져오기
                Tool tool = toolManager.getCurrentTool();

                if (tool != null) {
                    // 화면 좌표를 캔버스 좌표로 변환하여 도구에 전달
                    tool.mousePressed(toCanvas(e));
                    repaint();
                }
            }

            // 마우스를 누른 상태로 이동했을 때
            @Override
            public void mouseDragged(MouseEvent e) {

                // 마우스 포인터가 패널 내부에 있으면 좌표 저장
                pointer = contains(e.getPoint()) ? e.getPoint() : null;

                // 화면 이동 중인 경우
                if (panButton != MouseEvent.NOBUTTON) {

                    // 이전 좌표와 현재 좌표의 차이만큼 화면 이동
                    panBy(
                        e.getX() - panLastX,
                        e.getY() - panLastY
                    );

                    // 다음 이동을 위해 현재 좌표 저장
                    panLastX = e.getX();
                    panLastY = e.getY();

                } else if (toolButton != MouseEvent.NOBUTTON
                        && drawingAllowed) {

                    // 도구를 사용 중인 경우
                    Tool tool = toolManager.getCurrentTool();

                    if (tool != null) {
                        // 변환된 캔버스 좌표를 도구에 전달
                        tool.mouseDragged(toCanvas(e));
                        repaint();
                    }
                }

                // 현재 커서 위치를 서버에 전송
                sendCursorPosition();
            }

            // 마우스를 움직였을 때
            @Override
            public void mouseMoved(MouseEvent e) {

                // 현재 마우스 포인터 좌표 저장
                pointer = e.getPoint();

                // 변경된 커서 위치를 서버에 전송
                sendCursorPosition();
            }

            // 마우스가 패널 영역을 벗어났을 때
            @Override
            public void mouseExited(MouseEvent e) {

                // 현재 포인터 정보 초기화
                pointer = null;
            }

            // 마우스 버튼을 놓았을 때
            @Override
            public void mouseReleased(MouseEvent e) {

                // 화면 이동 버튼을 놓은 경우
                if (e.getButton() == panButton) {
                    panButton = MouseEvent.NOBUTTON;

                    // 기본 커서로 복원
                    setCursor(Cursor.getDefaultCursor());

                } else if (e.getButton() == toolButton) {

                    // 도구 사용 버튼 초기화
                    toolButton = MouseEvent.NOBUTTON;

                    if (drawingAllowed) {
                        Tool tool = toolManager.getCurrentTool();

                        if (tool != null) {
                            // 도구에 마우스 버튼을 놓은 위치 전달
                            tool.mouseReleased(toCanvas(e));
                            repaint();
                        }
                    }
                }
            }

            // 마우스 휠을 움직였을 때
            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {

                // 휠 이동량을 픽셀 단위로 변환
                int amount = (int) Math.round(
                    e.getPreciseWheelRotation() * WHEEL_STEP
                );

                // Shift 키를 누른 상태이면 가로 방향으로 이동
                if (e.isShiftDown()) {
                    panBy(-amount, 0);
                } else {
                    // 기본적으로 세로 방향으로 이동
                    panBy(0, -amount);
                }
            }
        };

        // 마우스 이벤트 리스너 등록
        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);
        addMouseWheelListener(mouseHandler);
    }

    /*
     * 현재 사용자의 그리기 권한을 설정한다.
     *
     * @param allowed 그리기 가능 여부
     */
    public void setDrawingAllowed(boolean allowed) {
        drawingAllowed = allowed;

        // 그리기 권한이 해제되면 진행 중인 도구 입력 취소
        if (!allowed && toolButton != MouseEvent.NOBUTTON) {
            toolButton = MouseEvent.NOBUTTON;
        }

        // 변경된 권한 상태를 화면에 반영
        repaint();
    }

    /*
     * 마우스 이벤트가 화면 이동 버튼에 해당하는지 확인한다.
     * 마우스 가운데 버튼 또는 오른쪽 버튼을 화면 이동에 사용한다.
     *
     * @param e 마우스 이벤트
     * @return 화면 이동 버튼이면 true
     */
    private static boolean isPanButton(MouseEvent e) {
        return e.getButton() == MouseEvent.BUTTON2
            || e.getButton() == MouseEvent.BUTTON3;
    }

    /*
     * 마우스 이벤트의 화면 좌표를 캔버스 좌표로 변환한다.
     * 화면 이동량(offsetX, offsetY)을 빼서 실제 캔버스 위치를 계산한다.
     *
     * @param e 원본 마우스 이벤트
     * @return 캔버스 좌표로 변환된 마우스 이벤트
     */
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

    /*
     * 캔버스 좌표를 화면 좌표로 변환한다.
     *
     * @param canvasX 캔버스 X 좌표
     * @param canvasY 캔버스 Y 좌표
     * @return 변환된 화면 좌표
     */
    public Point toScreen(int canvasX, int canvasY) {
        return new Point(canvasX + offsetX, canvasY + offsetY);
    }

    /*
     * 캔버스 화면을 지정한 거리만큼 이동한다.
     *
     * @param dx 가로 이동 거리
     * @param dy 세로 이동 거리
     */
    private void panBy(int dx, int dy) {

        // 이동 거리가 없으면 종료
        if (dx == 0 && dy == 0) {
            return;
        }

        // 화면 이동량 갱신
        offsetX += dx;
        offsetY += dy;

        // 패널에 추가된 모든 컴포넌트의 위치도 함께 이동
        for (Component child : getComponents()) {
            child.setLocation(
                child.getX() + dx,
                child.getY() + dy
            );
        }

        // 화면 이동 후 커서 위치 전송 및 화면 갱신
        sendCursorPosition();
        repaint();
    }

    /*
     * 화면 이동량을 초기화하여 캔버스를 처음 위치로 되돌린다.
     */
    public void resetView() {
        panBy(-offsetX, -offsetY);
    }

    /*
     * 캔버스의 그래픽 요소를 화면에 그린다.
     * 격자, 캔버스 객체, 도구 미리보기, 원격 커서 등을 순서대로 표시한다.
     *
     * @param g 화면에 그릴 그래픽 객체
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        // 화면 이동량에 따라 격자 표시
        drawPaper(g);

        // 기존 Graphics 객체와 분리된 그래픽 객체 생성
        Graphics2D world = (Graphics2D) g.create();

        // 캔버스의 화면 이동량 적용
        world.translate(offsetX, offsetY);

        // 현재 캔버스에 존재하는 객체 목록 가져오기
        List<CanvasObject> objects = objectManager.getObjects();

        // 캔버스 객체들을 순서대로 화면에 그리기
        for (CanvasObject object : objects) {

            // 각 객체마다 별도의 그래픽 객체 생성
            Graphics2D g2 = (Graphics2D) world.create();

            // 도형의 가장자리를 부드럽게 표시
            g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
            );

            // 객체의 실제 그리기 작업 수행
            object.draw(g2);

            // 사용한 그래픽 객체 해제
            g2.dispose();
        }

        // 현재 선택된 도구 가져오기
        Tool tool = toolManager.getCurrentTool();

        // 도구가 선택되어 있고 그리기 권한이 있는 경우
        if (tool != null && drawingAllowed) {

            Graphics2D g2 = (Graphics2D) world.create();

            // 도구 미리보기의 가장자리를 부드럽게 표시
            g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
            );

            // 현재 도구의 미리보기 그리기
            tool.drawPreview(g2);

            g2.dispose();
        }

        // 캔버스 상태 정보를 화면 하단에 표시
        g.setColor(paper == common.BoardBackground.CHALK ? Color.LIGHT_GRAY : Color.GRAY);
        g.drawString(
            "객체 수: " + objects.size()
            + "    화면 위치: (" + (-offsetX) + ", " + (-offsetY) + ")"
            + "    오른쪽 버튼 드래그 / 휠: 화면 이동"
            + (drawingAllowed ? "" : "    [그리기 권한 없음]"),
            10,
            getHeight() - 10
        );

        // 다른 사용자들의 원격 커서 표시
        for (Map.Entry<String, Point> entry : remoteCursors.entrySet()) {

            // 사용자 이름과 커서 좌표 가져오기
            String userName = entry.getKey();
            Point point = entry.getValue();

            Graphics2D g2 = (Graphics2D) world.create();

            // 사용자별로 지정된 커서 색상 가져오기
            Color cursorColor = getCursorColor(userName);

            // 정확한 위치는 색 점으로, 선택 도구와 참여자 이름은 옆 배지로 표시한다.
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = g2.getFontMetrics().stringWidth(userName) + 38;
            int x = point.x + 8;
            int y = point.y - 30;
            if (x + offsetX + w > getWidth()) x = point.x - w - 8;
            if (y + offsetY < 0) y = point.y + 8;
            g2.setColor(Color.WHITE);
            g2.fillOval(point.x - 5, point.y - 5, 11, 11);
            g2.fillRoundRect(x, y, w, 26, 12, 12);
            g2.setColor(cursorColor);
            g2.fillOval(point.x - 3, point.y - 3, 7, 7);
            g2.drawRoundRect(x, y, w, 26, 12, 12);
            var icon = ToolIcons.icon(ToolIcons.name(cursorTools.get(userName)), 17);
            if (icon != null) icon.paintIcon(this, g2, x + 6, y + 4);
            g2.setColor(new Color(32, 49, 71));
            g2.drawString(userName, x + 28, y + 17);
            g2.dispose();
        }

        // 생성한 그래픽 객체 해제
        world.dispose();
    }

    /*
     * 캔버스 배경에 격자를 그린다.
     * 화면 이동량을 고려하여 격자가 이동한 상태에서도 일정한 간격을 유지한다.
     *
     * @param g 화면에 그릴 그래픽 객체
     */
    private void drawPaper(Graphics g) {
        if (paper == common.BoardBackground.PLAIN || paper == common.BoardBackground.CHALK) return;
        int step = paper == common.BoardBackground.RULED ? 34 : 24;
        int left = Math.floorMod(offsetX, step);
        int top = Math.floorMod(offsetY, step);
        if (paper == common.BoardBackground.DOTS) {
            g.setColor(new Color(184, 195, 209));
            for (int y = top; y < getHeight(); y += step)
                for (int x = left; x < getWidth(); x += step) g.fillRect(x, y, 2, 2);
            return;
        }
        g.setColor(new Color(214, 226, 240));
        for (int y = top; y < getHeight(); y += step) g.drawLine(0, y, getWidth(), y);
        if (paper == common.BoardBackground.GRID)
            for (int x = left; x < getWidth(); x += step) g.drawLine(x, 0, x, getHeight());
    }

    /*
     * 사용자별 원격 커서 색상을 가져온다.
     * 아직 색상이 지정되지 않은 사용자라면 팔레트에서 새로운 색상을 할당한다.
     *
     * @param userName 사용자 이름
     * @return 해당 사용자의 커서 색상
     */
    private Color getCursorColor(String userName) {
        return cursorColors.computeIfAbsent(
            userName,
            name -> CURSOR_PALETTE[
                cursorColors.size() % CURSOR_PALETTE.length
            ]
        );
    }

    /*
     * 현재 마우스 포인터 위치를 캔버스 좌표로 변환하여 서버에 전송한다.
     * 서버는 이 정보를 다른 클라이언트에게 전달한다.
     */
    private void sendCursorPosition() {

        // 포인터 위치 정보가 존재하는 경우에만 전송
        if (pointer != null) {
            connection.send(
                Message.cursorMove(
                    pointer.x - offsetX,
                    pointer.y - offsetY,
                    cursorTool
                )
            );
        }
    }

    /*
     * 다른 사용자의 원격 커서 위치를 갱신한다.
     *
     * @param userName 사용자 이름
     * @param x        캔버스 X 좌표
     * @param y        캔버스 Y 좌표
     */
    public void updateRemoteCursor(
            String userName, int x, int y, String tool) {

        // 사용자 이름을 키로 하여 커서 좌표 저장
        remoteCursors.put(userName, new Point(x, y));
        cursorTools.put(userName, tool);

        // 변경된 커서 위치를 화면에 반영
        repaint();
    }

    /*
     * 퇴장한 사용자의 원격 커서와 커서 색상 정보를 제거한다.
     *
     * @param userName 퇴장한 사용자 이름
     */
    public void removeRemoteCursor(String userName) {

        // 원격 커서 좌표 제거
        remoteCursors.remove(userName);
        cursorTools.remove(userName);

        // 사용자에게 할당된 커서 색상 정보 제거
        cursorColors.remove(userName);

        // 화면 갱신
        repaint();
    }

    /*
     * 지정한 사용자의 원격 커서가 화면 중앙에 오도록 캔버스를 이동한다.
     *
     * @param userName 이동할 원격 커서의 사용자 이름
     */
    public void moveToRemoteCursor(String userName) {

        // 해당 사용자의 원격 커서 좌표 가져오기
        Point point = remoteCursors.get(userName);

        // 커서 정보가 없으면 이동하지 않음
        if (point == null) {
            return;
        }

        // 캔버스 좌표를 현재 화면 좌표로 변환
        int screenX = point.x + offsetX;
        int screenY = point.y + offsetY;

        // 커서가 화면 중앙에 위치하도록 이동 거리 계산
        int dx = getWidth() / 2 - screenX;
        int dy = getHeight() / 2 - screenY;

        // 계산된 거리만큼 화면 이동
        panBy(dx, dy);
    }
}