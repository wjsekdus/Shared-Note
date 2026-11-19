package client;

import java.io.IOException;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import client.core.FeatureRegistry;
import client.core.HistoryManager;
import client.core.ObjectManager;
import client.core.OperationApplier;
import client.core.ToolManager;
import client.feature.drawing.PenFeature;
import client.feature.test.TestFeature;
import client.network.ServerConnection;
import client.ui.MainFrame;
import common.Message;

/**
 * 프로그램 시작점. 서버에 접속하고 관리자 객체를 만들고 기능을 등록한 뒤 창을 띄운다.
 * 새 기능을 추가할 때는 아래 register(...) 줄만 하나 추가하면 된다.
 * 먼저 server.Server를 실행해 두어야 한다.
 */
public class Main {

    public static void main(String[] args) {
        // Swing 화면은 반드시 이벤트 처리 스레드(EDT)에서 만들고 다뤄야 한다.
    	// 전달 받은 작업을 EDT 에서 나중에 실행하도록 예약 EDT 이벤트 큐
        SwingUtilities.invokeLater(() -> {
        	// JOptionPane = Swing 에서 제공하는 대화상자 (Dialog) 클래스
            String host = JOptionPane.showInputDialog(null, "서버 주소를 입력하세요.", "localhost");
            if (host == null) {
                System.exit(0);
            }
            ServerConnection connection;
            try {
                connection = new ServerConnection(host.trim(), Message.PORT); //Message.port = 5000
            } catch (IOException e) {
                JOptionPane.showMessageDialog(null, "서버에 연결하지 못했습니다: " + e.getMessage(),
                        "연결 실패", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
                return;
            }
            // 프로젝트 관리자 생성
            ObjectManager objectManager = new ObjectManager(); // 캔버스 위 객체 목록
            ToolManager toolManager = new ToolManager(); // 지금 선택된 도구
            HistoryManager historyManager = new HistoryManager(connection); // 서버로 작업 보내는 창구
            FeatureRegistry featureRegistry = new FeatureRegistry(); // 기능 목록

            featureRegistry.register(new TestFeature(historyManager)); // 기능 등록 한 줄
            featureRegistry.register(new PenFeature(historyManager, objectManager));

            OperationApplier operationApplier = new OperationApplier(objectManager, featureRegistry);
            MainFrame frame = new MainFrame(featureRegistry, objectManager, toolManager, historyManager);
            // 기능 등록이 끝난 뒤 수신을 시작해야, 서버가 보낸 객체를 다시 만들 기능을 찾을 수 있다.
            connection.startReceiving(operation -> {
                operationApplier.apply(operation);
                frame.repaint();
            }, () -> {
                JOptionPane.showMessageDialog(frame, "서버와 연결이 끊어졌습니다. 프로그램을 종료합니다.",
                        "연결 끊김", JOptionPane.WARNING_MESSAGE);
                System.exit(0);
            });
            frame.setVisible(true);
        });
    }
}
