package server;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

import common.Message;

/**
 * 클라이언트 한 명과의 연결. 클라이언트마다 스레드 하나에서 run()이 메시지를 받아 Server에 넘긴다.
 */
class ClientHandler implements Runnable {

    private final Socket socket;
    private final Server server;
    private ObjectOutputStream out;

    ClientHandler(Socket socket, Server server) {
        this.socket = socket;
        this.server = server;
    }

    @Override
    public void run() {
        try {
            // 스트림 생성은 상대 헤더를 기다리므로 접속 대기 스레드가 아닌 여기서 한다.
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
            in.setObjectInputFilter(Message.INPUT_FILTER);

            server.addClient(this);
            while (true) {
                server.handle((Message) in.readObject());
            }
        } catch (IOException | ClassNotFoundException | ClassCastException e) {
            System.out.println("연결 종료: " + socket.getRemoteSocketAddress());
        } finally {
            server.removeClient(this);
            close();
        }
    }

    /** 메시지를 보낸다. 실패하면 연결을 닫고, 수신 루프가 끝나면서 목록에서 빠진다. */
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
            // 이미 닫힌 연결이므로 더 할 일이 없다.
        }
    }
}
