package server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.function.Consumer;

import common.Message;

/**
 * 서버 소켓의 생명주기와 클라이언트 접속을 관리한다.
 * 방의 입퇴장 규칙은 RoomService에 위임한다.
 */
public class ServerController {

    // 서버 로그를 출력하기 위한 함수
    private final Consumer<String> logger;

    // 방 생성, 입장, 퇴장 등 방 관련 기능을 담당하는 객체
    private final RoomService roomService;

    // 클라이언트 메시지의 종류에 따라 적절한 핸들러로 전달하는 객체
    private final ServerMessageDispatcher messageDispatcher;

    // 클라이언트의 접속 요청을 기다리는 서버 소켓
    private ServerSocket serverSocket;

    // 서버 실행 상태를 저장하는 변수
    // volatile: 여러 스레드에서 변경된 값을 서로 바로 확인할 수 있도록 함
    private volatile boolean running;

    /*
     * 생성자
     * logger: 서버 로그를 출력할 때 사용할 함수
     */
    public ServerController(Consumer<String> logger) {

        this.logger = logger;

        // 메시지 핸들러들이 공통으로 사용할 기능을 제공하는 객체 생성
        MessageHandlerContext context =
            new MessageHandlerContext(logger);

        // 공통 Context를 전달하여 메시지 디스패처 생성
        messageDispatcher = new ServerMessageDispatcher(context);

        // 메시지 디스패처와 로그 출력 함수를 전달하여 방 관리 객체 생성
        roomService = new RoomService(messageDispatcher, logger);
    }

    /*
     * 서버를 시작하는 메서드
     * 서버 소켓을 생성하고 클라이언트 접속을 기다리는 스레드 실행
     */
    public void startServer() throws IOException {

        // Message에 정의된 포트 번호 문자열을 정수로 변환
        int port = Integer.parseInt(Message.PORT);

        // 포트 번호가 지정된 범위에 있는지 확인
        if (port < 49152 || port > 65535) {
            throw new NumberFormatException();
        }

        // 이미 서버가 실행 중이라면 중복 실행하지 않음
        if (running) {
            return;
        }

        // 지정한 포트 번호로 서버 소켓 생성
        serverSocket = new ServerSocket(port);

        // 서버 실행 상태로 변경
        running = true;

        // 서버 시작 로그 출력
        logger.accept("Server Running... Port: " + port);

        // 클라이언트 접속을 기다리는 스레드 생성 및 실행
        new Thread(
            this::acceptClients,
            "Server-Accept"
        ).start();
    }

    /*
     * 클라이언트의 접속 요청을 계속 기다리는 메서드
     * 접속한 클라이언트마다 별도의 스레드를 생성하여 통신 처리
     */
    private void acceptClients() {

        // 서버가 실행 중인 동안 접속 요청 대기
        while (running) {

            try {
                // 클라이언트의 접속 요청을 기다리고 연결 수락
                // accept()는 클라이언트가 접속할 때까지 대기
                Socket socket = serverSocket.accept();

                // 접속한 클라이언트의 주소와 포트 번호를 로그로 출력
                logger.accept(
                    "Client Connected: "
                    + socket.getRemoteSocketAddress()
                );

                // 클라이언트별 통신을 담당하는 객체 생성
                ClientConnection client =
                    new ClientConnection(socket, this);

                // 해당 클라이언트의 통신을 담당할 별도 스레드 생성 및 실행
                new Thread(
                    client,
                    "client-" + socket.getPort()
                ).start();

            } catch (SocketException e) {

                // 서버가 실행 중인데 소켓 오류가 발생한 경우 오류 로그 출력
                if (running) {
                    logger.accept(
                        "Server Socket Error: " + e.getMessage()
                    );
                }

                // 소켓 오류 발생 시 접속 대기 반복문 종료
                break;

            } catch (IOException e) {

                // 서버가 실행 중인 상태에서 연결 오류가 발생한 경우 로그 출력
                if (running) {
                    logger.accept(
                        "Connection Error: " + e.getMessage()
                    );
                }
            }
        }
    }

    /*
     * 서버를 종료하는 메서드
     */
    public void stopServer() {

        // 서버 실행 상태를 false로 변경하여 접속 대기 반복문 종료
        running = false;

        // 서버 소켓이 생성되어 있고 아직 닫히지 않았다면 종료
        if (serverSocket != null && !serverSocket.isClosed()) {

            try {
                // 서버 소켓을 닫아 클라이언트 접속 대기 중인 accept()도 해제
                serverSocket.close();

            } catch (IOException e) {

                // 서버 소켓 종료 중 오류가 발생하면 로그 출력
                logger.accept(
                    "Server Close Error: " + e.getMessage()
                );
            }
        }
    }

    // 현재 서버에 존재하는 방 이름 목록을 RoomService에 요청
    String[] getRoomNames() {
        return roomService.getRoomNames();
    }

    /*
     * 클라이언트의 방 입장을 RoomService에 위임
     * 반환값: 방 입장 성공 여부
     */
    boolean addClient(
            ClientConnection client,
            String userName,
            String roomName,
            boolean createRoom) {

        return roomService.addClient(
            client, userName, roomName, createRoom
        );
    }

    // 클라이언트의 방 퇴장을 RoomService에 위임
    void removeClient(ClientConnection client) {
        roomService.removeClient(client);
    }

    /*
     * 클라이언트가 보낸 메시지를 MessageDispatcher에 전달
     * 메시지 종류에 맞는 핸들러에서 실제 처리 수행
     */
    void handle(Message message, ClientConnection sender) {
        // 입퇴장과 방장 변경 사이에 바탕 권한 검사와 전파가 끼어들지 않도록 같은 잠금을 쓴다.
        if (message != null && (message.getType() == Message.Type.SET_BACKGROUND
                || message.getType() == Message.Type.TRANSFER_OWNER)) {
            synchronized (roomService) {
                messageDispatcher.dispatch(message, sender);
            }
            return;
        }
        messageDispatcher.dispatch(message, sender);
    }

}