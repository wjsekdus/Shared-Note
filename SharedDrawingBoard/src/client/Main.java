
package client;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import client.core.FeatureRegistry;
import client.core.HistoryManager;
import client.core.ObjectManager;
import client.core.OperationApplier;
import client.core.ToolManager;
import client.feature.drawing.PenFeature;
import client.feature.test.TestFeature;
import client.feature.text.TextFeature;
import client.network.ServerConnection;
import client.ui.MainFrame;

public class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ClientLoginFrame loginFrame =
                new ClientLoginFrame(Main::startClient);

            loginFrame.setVisible(true);
        });
    }

    // 서버 연결 성공 후 클라이언트 실행
    private static void startClient(String userName, ServerConnection connection) {
        // 프로젝트 관리자 생성
        ObjectManager objectManager = new ObjectManager();
        ToolManager toolManager = new ToolManager();
        HistoryManager historyManager = new HistoryManager(connection);
        FeatureRegistry featureRegistry = new FeatureRegistry();

        // 기능 등록
        featureRegistry.register(new TestFeature(historyManager));
        featureRegistry.register(new PenFeature(historyManager, objectManager));
        featureRegistry.register(new TextFeature(historyManager, objectManager));

        OperationApplier operationApplier =
            new OperationApplier(objectManager, featureRegistry);

        MainFrame frame = new MainFrame(
            featureRegistry,
            objectManager,
            toolManager,
            historyManager,
            connection
        );

        // 임시로 창 제목에 닉네임 표시
        frame.setTitle("공유 낙서장 - " + userName);

        // 서버 메시지 수신
        connection.startReceiving(message -> {

            switch (message.getType()) {

                case APPLY -> {
                    operationApplier.apply(message.getOperation());
                    frame.repaint();
                }

                case JOIN -> {
                    frame.addParticipant(message.getUserName());
                }

                case LEAVE -> {
                    frame.removeParticipant(message.getUserName());
                    frame.removeRemoteCursor(message.getUserName());
                }

                case CURSOR_APPLY -> {
                    frame.updateRemoteCursor(
                        message.getUserName(),
                        message.getX(),
                        message.getY()
                    );
                }
                case CHAT -> {
                	frame.addChatMessage(
                	    message.getUserName(),
                	    message.getChatText()
                	);
                }
                default -> {
                }
            }

        }, () -> {
            JOptionPane.showMessageDialog(frame,
                    "서버와 연결이 끊어졌습니다.",
                    "연결 끊김",
                    JOptionPane.WARNING_MESSAGE);
            System.exit(0);
        });
        frame.setVisible(true);
    }
}