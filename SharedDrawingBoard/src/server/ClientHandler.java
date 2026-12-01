package server;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

import common.Message;

/*
 클라이언트 각각과 통신 담당. 클라이언트로 송신, 클라이언트 메시지 수신
 server.Server.acceptClients()에서 클라이언트 접속 시 스레드 생성
 */
class ClientHandler implements Runnable {

    private final Socket socket;
    private final Server server;
    private ObjectOutputStream out;
    private ObjectInputStream in;
    
    private String userName;
    String getUserName() {
        return userName;
    }
    
    ClientHandler(Socket socket, Server server) {
        this.socket = socket;
        this.server = server;
    }

    @Override
    public void run() {
        try {
            // 스트림 생성은 상대 헤더를 기다리므로 접속 대기 스레드가 아닌 여기서 한다.
            out = new ObjectOutputStream(socket.getOutputStream());  // 출력 객체 스트림
            out.flush();
            in = new ObjectInputStream(socket.getInputStream());  // 입력 객체 스트림
            in.setObjectInputFilter(Message.INPUT_FILTER);

            // 첫 메시지는 JOIN
            Message firstMessage = (Message) in.readObject();
            if (firstMessage.getType() != Message.Type.JOIN
                    || firstMessage.getUserName() == null
                    || firstMessage.getUserName().isBlank()) {
                return;
            }

            userName = firstMessage.getUserName();

            if (!server.addClient(this, userName)) {
                return;
            }

            // 일반 메시지 수신
            while (true) {
                Message message = (Message) in.readObject();
                server.handle(message, this);
            }
            
        } catch (IOException | ClassNotFoundException | ClassCastException e) {
        	// IOException	연결 종료, 데이터 수신 오류 등
        	// ClassNotFoundException	수신한 객체의 클래스를 찾을 수 없음
        	// ClassCastException	수신한 객체를 Message로 변환할 수 없음
            System.out.println("연결 종료: " + socket.getRemoteSocketAddress());
        } finally {
            server.removeClient(this);  // 클라이언트 제거
            close();
        }
    }

    // 메시지 전송(server.Server.broadcast()에서 사용)
    synchronized void send(Message message) {
        try {
            out.writeObject(message);
            out.reset();
            out.flush();
        } catch (IOException e) {
            close();
        }
    }

    private void close() {
        try {
            socket.close();
        } catch (IOException e) {
        	e.printStackTrace();
        }
    }
}
