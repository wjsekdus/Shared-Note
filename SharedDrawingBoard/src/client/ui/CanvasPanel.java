package client.ui;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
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
 */
public class CanvasPanel extends JPanel {

    private final ObjectManager objectManager;
    private final ToolManager toolManager;
    
    private final ServerConnection connection;
    // 사용자 이름을 기준으로 다른 사용자의 커서 좌표 저장
    private final Map<String, Point> remoteCursors = new HashMap<>();
    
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
                Tool tool = toolManager.getCurrentTool();
                if (tool != null) {
                    tool.mousePressed(e);
                    repaint();
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                Tool tool = toolManager.getCurrentTool();
                if (tool != null) {
                    tool.mouseDragged(e);
                    repaint();
                }
                sendCursorPosition(e);
            }
            
            @Override
            public void mouseMoved(MouseEvent e) {
                sendCursorPosition(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                Tool tool = toolManager.getCurrentTool();
                if (tool != null) {
                    tool.mouseReleased(e);
                    repaint();
                }
            }
        };
        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);
    }

    @Override
    // 객체들에게 그리기를 요청하는 역할. 실제 그림 그리기는 CavasObject 구현 클래스 draw()
    protected void paintComponent(Graphics g) {
    	// repaint() 가 요청되가나 창 크기가 변경되면 Swing이 호출
        super.paintComponent(g);
        // 현재 캔버스에 존재하는 객체 가져오기
        List<CanvasObject> objects = objectManager.getObjects();
        for (CanvasObject object : objects) {
            // 객체마다 Graphics 복사본을 넘겨, 한 객체가 바꾼 색·선 굵기가 다음 객체에 번지지 않게 한다.
        	// 예) 색상 빨간색 선택 후 다음 그리기 -> 빨간색 으로 출력되는 문제 차단
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            object.draw(g2);
            // 리소스 정리
            g2.dispose();
        }
        // 현재 도구의 임시 모습(예: 펜으로 그리는 중인 선)을 객체들 위에 그린다.
        Tool tool = toolManager.getCurrentTool();
        if (tool != null) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            tool.drawPreview(g2);
            g2.dispose();
        }
        // 테스트 확인용: 현재 ObjectManager에 저장된 객체 수
        g.setColor(Color.GRAY);
        g.drawString("객체 수: " + objects.size(), 10, getHeight() - 10);
        
        // 다른 사용자들의 커서 그리기
        for (Map.Entry<String, Point> entry : remoteCursors.entrySet()) {
            String userName = entry.getKey();
            Point point = entry.getValue();

            Graphics2D g2 = (Graphics2D) g.create();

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
    }
    
    // 커서 좌표 전송
    private void sendCursorPosition(MouseEvent e) {
        connection.send(Message.cursorMove(e.getX(), e.getY()));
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
}
