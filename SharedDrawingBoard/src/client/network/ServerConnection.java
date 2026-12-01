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

public class ServerConnection implements AutoCloseable {
	
    private static final int CONNECT_TIMEOUT_MS = 3000;

    private final Socket socket;
    private final ObjectOutputStream out;
    private final ObjectInputStream in;

    public ServerConnection(String host, int port) throws IOException {
        socket = new Socket();
        socket.connect(
            new InetSocketAddress(host, port),
            CONNECT_TIMEOUT_MS
        );

        out = new ObjectOutputStream(socket.getOutputStream());
        out.flush();

        in = new ObjectInputStream(socket.getInputStream());
        in.setObjectInputFilter(Message.INPUT_FILTER);
    }

    public synchronized void send(Message message) {
        try {
            out.writeObject(message);
            out.reset();
            out.flush();

        } catch (IOException e) {
            throw new UncheckedIOException(
                "서버로 메시지를 보내지 못했습니다.", e
            );
        }
    }

    public Message receive() throws IOException, ClassNotFoundException {
        try {
            return (Message) in.readObject();

        } catch (ClassCastException e) {
            throw new IOException("잘못된 메시지 형식입니다.", e);
        }
    }

    // 방 목록 요청
    public String[] requestRoomList() throws IOException, ClassNotFoundException {
        send(Message.roomListRequest());

        Message response = receive();

        if (response.getType() != Message.Type.ROOM_LIST) {
            throw new IOException("방 목록을 가져오지 못했습니다.");
        }

        return response.getRoomNames();
    }

    public void startReceiving(
        Consumer<Message> onMessage,
        Runnable onDisconnected
    ) {
        Thread receiver = new Thread(() -> {
            try {
                while (true) {
                    Message message = receive();

                    SwingUtilities.invokeLater(
                        () -> onMessage.accept(message)
                    );
                }

            } catch (IOException | ClassNotFoundException e) {
                SwingUtilities.invokeLater(onDisconnected);
            }

        }, "server-receiver");

        receiver.setDaemon(true);
        receiver.start();
    }

    @Override
    public void close() {
        try {
            socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
