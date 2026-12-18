package client.network;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.function.Consumer;

import javax.swing.SwingUtilities;

import common.Message;

/*
 * 서버와의 네트워크 연결 및 메시지 송수신을 담당한다.
 * 서버 연결, 메시지 전송 및 수신, 연결 종료 기능을 제공한다.
 */
public class ServerConnection implements AutoCloseable {

    // 서버 연결 시 최대 대기 시간 (3초)
    private static final int CONNECT_TIMEOUT_MS = 3000;

    private final Socket socket;
    private final ObjectOutputStream out;
    private final ObjectInputStream in;

    /*
     * 서버에 연결하고 객체 입출력 스트림을 생성한다.
     *
     * @param host 서버 IP 주소
     * @param port 서버 포트 번호
     * @throws IOException 서버 연결 또는 스트림 생성 실패 시 발생
     */
    public ServerConnection(String host, int port) throws IOException {

        // 소켓 생성 및 서버 연결
        socket = new Socket();
        socket.connect(
            new InetSocketAddress(host, port),
            CONNECT_TIMEOUT_MS
        );

        // 객체 출력 스트림 생성 및 헤더 전송
        out = new ObjectOutputStream(socket.getOutputStream());
        out.flush();

        // 객체 입력 스트림 생성 및 역직렬화 필터 설정
        in = new ObjectInputStream(socket.getInputStream());
        in.setObjectInputFilter(Message.INPUT_FILTER);
    }

    /*
     * 서버로 메시지를 전송한다.
     * 여러 스레드에서 동시에 전송하더라도 순서가 꼬이지 않도록 동기화한다.
     *
     * @param message 서버로 전송할 메시지
     */
    public synchronized void send(Message message) {
        try {
            // 객체를 직렬화하여 전송
            out.writeObject(message);

            // 객체 참조 정보를 초기화하여 변경된 객체도 새롭게 전송
            out.reset();

            // 버퍼에 남아 있는 데이터를 즉시 전송
            out.flush();

        } catch (IOException e) {
            // IOException을 UncheckedIOException으로 변환하여 전달
            throw new UncheckedIOException(
                "서버로 메시지를 보내지 못했습니다.", e
            );
        }
    }

    /*
     * 서버로부터 메시지를 수신한다.
     *
     * @return 수신한 메시지
     * @throws IOException 메시지 수신 또는 형식 오류 시 발생
     * @throws ClassNotFoundException 역직렬화할 클래스를 찾지 못한 경우 발생
     */
    public Message receive() throws IOException, ClassNotFoundException {
        try {
            // 객체를 역직렬화하여 메시지로 반환
            return (Message) in.readObject();

        } catch (ClassCastException e) {
            // 수신한 객체가 Message 타입이 아닌 경우 예외 발생
            throw new IOException("잘못된 메시지 형식입니다.", e);
        }
    }

    /*
     * 서버에 방 목록을 요청하고 응답을 반환한다.
     *
     * @return 서버에 생성된 방 이름 목록
     * @throws IOException 통신 오류 또는 잘못된 응답 시 발생
     * @throws ClassNotFoundException 역직렬화할 클래스를 찾지 못한 경우 발생
     */
    public String[] requestRoomList() throws IOException, ClassNotFoundException {

        // 서버에 방 목록 요청 메시지 전송
        send(Message.roomListRequest());

        // 서버의 응답 수신
        Message response = receive();

        // 응답 메시지 타입 확인
        if (response.getType() != Message.Type.ROOM_LIST) {
            throw new IOException("방 목록을 가져오지 못했습니다.");
        }

        // 응답에 포함된 방 이름 목록 반환
        return response.getRoomNames();
    }

    /*
     * 별도의 수신 스레드를 생성하여 서버 메시지를 지속적으로 수신한다.
     *
     * @param onMessage     메시지 수신 시 실행할 처리 함수
     * @param onDisconnected 서버 연결 종료 시 실행할 처리
     */
    public void startReceiving(
        Consumer<Message> onMessage,
        Runnable onDisconnected
    ) {

        // 서버 메시지를 지속적으로 수신할 스레드 생성
        Thread receiver = new Thread(() -> {
            try {
                while (true) {

                    // 서버로부터 메시지 수신
                    Message message = receive();

                    // 수신한 메시지 처리를 Swing 이벤트 디스패치 스레드에서 실행
                    SwingUtilities.invokeLater(
                        () -> onMessage.accept(message)
                    );
                }

            } catch (IOException | ClassNotFoundException e) {

                // 통신 오류 또는 역직렬화 오류 발생 시 연결 종료 처리
                SwingUtilities.invokeLater(onDisconnected);
            }

        }, "server-receiver");

        // 데몬 스레드로 설정하여 일반 스레드가 모두 종료되면 함께 종료
        receiver.setDaemon(true);

        // 수신 스레드 실행
        receiver.start();
    }

    /*
     * 서버와의 소켓 연결을 종료한다.
     * AutoCloseable을 구현하여 try-with-resources에서도 사용할 수 있다.
     */
    @Override
    public void close() {
        try {
            socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}