package server;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import common.Message;

public class ClientHandler implements Runnable {

    private final Socket socket;
    private final Server server;

    private ObjectOutputStream out;
    private ObjectInputStream in;

    private String userName;
    private Room room;

    ClientHandler(Socket socket, Server server) {
        this.socket = socket;
        this.server = server;
    }

    public String getUserName() {
        return userName;
    }

    void setUserName(String userName) {
        this.userName = userName;
    }

    public Room getRoom() {
        return room;
    }

    void setRoom(Room room) {
        this.room = room;
    }

    @Override
    public void run() {
        try {
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();

            in = new ObjectInputStream(socket.getInputStream());
            in.setObjectInputFilter(Message.INPUT_FILTER);

            Message firstMessage = (Message) in.readObject();

            // 방 목록 요청
            if (firstMessage.getType() == Message.Type.ROOM_LIST_REQUEST) {
                send(Message.roomList(server.getRoomNames()));
                return;
            }

            // 방 입장 요청
            if (firstMessage.getType() != Message.Type.JOIN
                    || firstMessage.getUserName() == null
                    || firstMessage.getRoomName() == null) {
                return;
            }

            userName = firstMessage.getUserName();

            boolean accepted = server.addClient(
                this,
                userName,
                firstMessage.getRoomName(),
                firstMessage.isCreateRoom()
            );

            if (!accepted) {
                return;
            }

            while (true) {
                Message message = (Message) in.readObject();
                server.handle(message, this);
            }

        } catch (IOException | ClassNotFoundException
                | ClassCastException e) {

            System.out.println(
                "연결 종료: " + socket.getRemoteSocketAddress()
            );

        } finally {
            server.removeClient(this);
            close();
        }
    }

    synchronized void send(Message message) {
        if (out == null || socket.isClosed()) {
            return;
        }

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
            // 이미 종료된 소켓
        }
    }
}