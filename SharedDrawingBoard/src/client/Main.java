package client;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import client.core.FeatureRegistry;
import client.core.HistoryManager;
import client.core.ObjectManager;
import client.core.OperationApplier;
import client.core.ToolManager;
import client.feature.calendar.CalendarFeature;
import client.feature.drawing.PenFeature;
import client.feature.table.TableFeature;
import client.feature.test.TestFeature;
import client.feature.text.TextFeature;
import client.network.ServerConnection;
import client.ui.MainFrame;

public class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            RoomListFrame roomListFrame = new RoomListFrame();
            roomListFrame.setVisible(true);
        });
    }

    public static void startClient(
            String userName,
            ServerConnection connection) {

        ObjectManager objectManager = new ObjectManager();
        ToolManager toolManager = new ToolManager();
        HistoryManager historyManager = new HistoryManager(connection);
        FeatureRegistry featureRegistry = new FeatureRegistry();

        featureRegistry.register(new TestFeature(historyManager));
        featureRegistry.register(
            new PenFeature(historyManager, objectManager)
        );
        featureRegistry.register(
            new TextFeature(historyManager, objectManager)
        );
        featureRegistry.register(
            new TableFeature(historyManager, objectManager)
        );
        featureRegistry.register(
            new CalendarFeature(historyManager, objectManager)
        );

        OperationApplier operationApplier =
            new OperationApplier(objectManager, featureRegistry);

        MainFrame frame = new MainFrame(
            featureRegistry,
            objectManager,
            toolManager,
            historyManager,
            connection,
            userName
        );

        frame.setTitle("공유 낙서장 - " + userName);

        connection.startReceiving(message -> {

            switch (message.getType()) {

                case APPLY -> {
                    operationApplier.apply(message.getOperation());
                    frame.repaint();
                }

                case JOIN ->
                    frame.addParticipant(message.getUserName());

                case LEAVE -> {
                    frame.removeParticipant(message.getUserName());
                    frame.removeRemoteCursor(message.getUserName());
                }

                case CURSOR_APPLY ->
                    frame.updateRemoteCursor(
                        message.getUserName(),
                        message.getX(),
                        message.getY()
                    );

                case CHAT ->
                    frame.addChatMessage(
                        message.getUserName(),
                        message.getChatText(),
                        message.getTargetName()
                    );

                case OWNER_CHANGED ->
                    frame.setOwner(message.getUserName());

                case RULE_STATE, TURN_CHANGED,
                     DRAW_PERMISSION_CHANGED ->
                    frame.setRuleState(message.getRuleState());

                default -> {
                }
            }

        }, () -> {

            JOptionPane.showMessageDialog(
                frame,
                "서버와 연결이 끊어졌습니다.",
                "연결 끊김",
                JOptionPane.WARNING_MESSAGE
            );

            System.exit(0);
        });

        frame.setVisible(true);
    }
}