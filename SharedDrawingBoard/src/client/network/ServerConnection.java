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
//import common.Operation;
//import java.util.function.Consumer;
/*
 서버와 통신 담당. 서버로 메시지 송신, 서버 메시지 수신(별도 스레드)
 */

// 서버와 통신 담당
public class ServerConnection {

    private static final int CONNECT_TIMEOUT_MS = 3000;  // 서버 연결을 기다리는 최대 시간(3초)

    private final Socket socket;
    private final ObjectOutputStream out;  // 전송
    private final ObjectInputStream in;  // 수신

    // 서버 접속
    public ServerConnection(String host, int port) throws IOException {  // throws IOException: 연결 과정에서 입출력 오류가 발생하면 호출한 곳으로 예외를 전달
        socket = new Socket();  // 소켓 생성
        socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);  // 서버 연결
        // 출력 스트림을 먼저 만들고 flush해야 상대의 입력 스트림 생성(헤더 읽기)이 멈추지 않는다.
        out = new ObjectOutputStream(socket.getOutputStream());  // 객체 출력 스트림
        out.flush();
        in = new ObjectInputStream(socket.getInputStream());  // 객체 입력 스트림
        in.setObjectInputFilter(Message.INPUT_FILTER);  // 예상하지 못한 객체 방지 필터. common.Message.INPUT_FILTER 참고
    }

    // 메시지 송신
    public synchronized void send(Message message) {  // 여러 스레드가 출력 스트림에 접근하면 데이터가 섞일 수 있음->동기화
        try {
            out.writeObject(message);
            out.reset();  // 같은 객체 이전 내용을 재사용 방지
            out.flush();  // 전송
        } catch (IOException e) {
            throw new UncheckedIOException("서버로 메시지를 보내지 못했습니다.", e);  // 호출한 쪽에 전달
        }
    }
    
    // 메시지 하나 수신
    public Message receive() throws IOException, ClassNotFoundException {
        try {
            return (Message) in.readObject();
        } catch (ClassCastException e) {
            throw new IOException("잘못된 메시지 형식입니다.", e);
        }
    }
    
    // 서버 메시지 수신 스레드
    public void startReceiving(Consumer<Message> onMessage, Runnable onDisconnected) {  // 받음(함수)--> Operation 타입 수정, 끊김 시 동작
        Thread receiver = new Thread(() -> { // 스레드 생성
            try {  // 스레드 작업 내용
                while (true) {
                    Message message = receive();;  // 객체 수신 대기
                    // 메시지 전체를 EDT에서 처리--> 수정( APPLY 타입 확인x )
                    SwingUtilities.invokeLater(() -> onMessage.accept(message));
                }

            } catch (IOException | ClassNotFoundException e) {
                SwingUtilities.invokeLater(onDisconnected);
            }

        }, "server-receiver");

        receiver.setDaemon(true);  // 모든 일반 스레드가 종료되면 자동으로 함께 종료(백그라운드)
        receiver.start();  // 스레드 시작
    }
    
    public void close() {
        try {
            socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}