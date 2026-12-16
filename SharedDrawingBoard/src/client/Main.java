package client;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import client.core.HistoryManager;
import client.core.ObjectManager;
import client.core.OperationApplier;
import client.core.ToolManager;
import client.network.ClientMessageDispatcher;
import client.network.ServerConnection;
import client.ui.MainFrame;

/*
 * 클라이언트 프로그램의 시작점.
 * 방 목록 화면을 실행하고, 방에 입장한 후 실제 낙서장 화면을 초기화한다.
 */
public class Main {

    // 프로그램 실행 시작점
    public static void main(String[] args) {

        // Swing UI는 이벤트 디스패치 스레드(EDT)에서 실행
        SwingUtilities.invokeLater(() -> {
            RoomListFrame roomListFrame = new RoomListFrame();
            roomListFrame.setVisible(true);
        });
    }

    /*
     * 낙서장 화면과 기능에 필요한 객체를 초기화하고 서버 통신을 시작한다.
     *
     * @param userName    방에 입장한 사용자의 이름
     * @param connection  서버와 연결된 통신 객체
     */
    public static void startClient(
            String userName,
            ServerConnection connection) {

        // 낙서장에 그려진 객체들의 목록을 관리
        ObjectManager objectManager = new ObjectManager();

        // 현재 선택된 도구 및 도구 관련 기능을 관리
        ToolManager toolManager = new ToolManager();

        // 작업 내역을 관리하고 서버에 작업 취소 및 재실행 요청
        HistoryManager historyManager = new HistoryManager(connection);

        // 사용 가능한 기능들을 등록하고 초기화
        // 각 기능은 필요한 관리자 객체를 전달받아 동작
        var featureRegistry =
            FeatureInitializer.initialize(historyManager, objectManager);

        // 서버에서 전달받은 작업(Operation)을 실제 객체 목록에 반영
        OperationApplier operationApplier =
            new OperationApplier(objectManager, featureRegistry);

        // 낙서장 메인 화면 생성
        MainFrame frame = new MainFrame(
            featureRegistry,
            objectManager,
            toolManager,
            historyManager,
            connection,
            userName
        );

        // 사용자 이름을 포함한 창 제목 설정
        frame.setTitle("공유 낙서장 - " + userName);

        // 서버에서 수신한 메시지를 적절한 기능으로 전달하는 디스패처
        ClientMessageDispatcher dispatcher = new ClientMessageDispatcher(
            frame,
            operationApplier
        );

        // 서버 메시지 수신 시작
        // 메시지가 도착하면 dispatcher를 통해 처리
        // 연결이 끊어지면 사용자에게 알리고 프로그램 종료
        connection.startReceiving(dispatcher::dispatch, () -> {
            JOptionPane.showMessageDialog(
                frame,
                "서버와 연결이 끊어졌습니다.",
                "연결 끊김",
                JOptionPane.WARNING_MESSAGE
            );

            System.exit(0);
        });

        // 초기화가 완료된 낙서장 화면 표시
        frame.setVisible(true);
    }
}