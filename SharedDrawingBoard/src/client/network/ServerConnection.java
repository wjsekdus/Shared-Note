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
import common.Operation;

/**
 * 서버와의 TCP 연결. 메시지를 보내고, 별도 수신 스레드에서 서버 메시지를 받는다.
 */
public class ServerConnection {

    private static final int CONNECT_TIMEOUT_MS = 3000;

    private final Socket socket;
    private final ObjectOutputStream out;
    private final ObjectInputStream in;

    /** 서버에 접속한다. 접속하지 못하면 IOException. */
    public ServerConnection(String host, int port) throws IOException {
        socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
        // 출력 스트림을 먼저 만들고 flush해야 상대의 입력 스트림 생성(헤더 읽기)이 멈추지 않는다.
        out = new ObjectOutputStream(socket.getOutputStream());
        out.flush();
        in = new ObjectInputStream(socket.getInputStream());
        in.setObjectInputFilter(Message.INPUT_FILTER);
    }

    /** 메시지를 서버로 보낸다. 보내지 못하면 UncheckedIOException. */
    public synchronized void send(Message message) {
        try {
            out.writeObject(message);
            // 같은 객체를 다시 보낼 때 이전 내용을 재사용하지 않도록 스트림 캐시를 비운다.
            out.reset();
            out.flush();
        } catch (IOException e) {
            throw new UncheckedIOException("서버로 메시지를 보내지 못했습니다.", e);
        }
    }

    /**
     * 수신 스레드를 시작한다. 받은 작업과 연결 끊김 알림은 SwingUtilities.invokeLater로
     * EDT에 넘겨 실행하므로, 두 콜백 안에서 ObjectManager와 화면을 바로 다뤄도 된다.
     */
    public void startReceiving(Consumer<Operation> onApply, Runnable onDisconnected) {
        Thread receiver = new Thread(() -> {
            try {
                while (true) {
                    Message message = (Message) in.readObject();
                    if (message.getType() == Message.Type.APPLY) {
                        Operation operation = message.getOperation();
                        SwingUtilities.invokeLater(() -> onApply.accept(operation));
                    }
                }
            } catch (IOException | ClassNotFoundException e) {
                SwingUtilities.invokeLater(onDisconnected);
            }
        }, "server-receiver");
        receiver.setDaemon(true);
        receiver.start();
    }
}
