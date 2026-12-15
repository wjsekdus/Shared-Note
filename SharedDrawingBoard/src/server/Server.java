
package server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.swing.*;
import javax.swing.border.EmptyBorder;

import common.Message;
import common.Operation;

public class Server extends JFrame {

    private static final long serialVersionUID = 1L;

    private final Map<String, Room> rooms = new LinkedHashMap<>();

    private JTextArea textArea;
    private JButton btnServerStart;

    private ServerSocket serverSocket;
    private volatile boolean running = false;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Server server = new Server();
            server.setVisible(true);
        });
    }

    public Server() {
        setTitle("Shared Drawing Server");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setBounds(100, 100, 338, 386);

        JPanel contentPane = new JPanel();
        contentPane.setBorder(new EmptyBorder(5, 5, 5, 5));
        setContentPane(contentPane);
        contentPane.setLayout(null);

        JScrollPane scrollPane = new JScrollPane();
        scrollPane.setBounds(12, 10, 300, 280);
        contentPane.add(scrollPane);

        textArea = new JTextArea();
        textArea.setEditable(false);
        scrollPane.setViewportView(textArea);

        btnServerStart = new JButton("Server Start");
        btnServerStart.setBounds(12, 300, 300, 35);
        contentPane.add(btnServerStart);

        btnServerStart.addActionListener(e -> startServer());
    }

    private void startServer() {
        try {
            int port = Integer.parseInt(Message.PORT);

            if (port < 49152 || port > 65535) {
                throw new NumberFormatException();
            }

            serverSocket = new ServerSocket(port);
            running = true;

            appendText("Server Running... Port: " + port);

            btnServerStart.setText("Server Running...");
            btnServerStart.setEnabled(false);
            new Thread(this::acceptClients, "Server-Accept").start();

        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(
                this, "포트 번호가 잘못 입력되었습니다"
            );
        } catch (IOException e) {
            appendText("Server Start Failed: " + e.getMessage());
            JOptionPane.showMessageDialog(this, "서버 시작 실패");
        }
    }

    private void acceptClients() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();

                appendText("Client Connected: "
                    + socket.getRemoteSocketAddress());

                ClientHandler client = new ClientHandler(socket, this);

                new Thread(
                    client, "client-" + socket.getPort()
                ).start();

            } catch (SocketException e) {
                if (running) {
                    appendText("Server Socket Error: " + e.getMessage());
                }
                break;

            } catch (IOException e) {
                appendText("Connection Error: " + e.getMessage());
            }
        }
    }

    // 방 목록 반환
    synchronized String[] getRoomNames() {
        return rooms.keySet().toArray(new String[0]);
    }

    // 클라이언트 입장
    synchronized boolean addClient(ClientHandler client, String userName, String roomName, boolean createRoom) {
        if (userName == null || userName.isBlank()
                || roomName == null || roomName.isBlank()) {
            client.send(Message.joinRejected());
            return false;
        }
        Room room;
        if (createRoom) {
            if (rooms.containsKey(roomName)) {
                client.send(Message.joinRejected());
                return false;
            }

            room = new Room(roomName);
            rooms.put(roomName, room);

        } else {
            room = rooms.get(roomName);

            if (room == null) {
                client.send(Message.joinRejected());
                return false;
            }
        }

        // 닉네임 중복 확인은 같은 방 안에서만 진행
        for (ClientHandler existing : room.getClients()) {
            if (existing.getUserName().equalsIgnoreCase(userName)) {
                client.send(Message.joinRejected());
                return false;
            }
        }

        client.setUserName(userName);
        client.setRoom(room);

        client.send(Message.joinAccepted());

        // 기존 참여자 목록 전달
        for (ClientHandler existing : room.getClients()) {
            client.send(Message.join(existing.getUserName()));
        }

        // 기존 캔버스 전달
        for (Operation operation : room.getCurrentObjects().values()) {
            client.send(Message.apply(operation));
        }

        room.addClient(client);
        client.send(Message.ownerChanged(room.getOwner().getUserName()));

        // 새 참여자 알림
        for (ClientHandler existing : room.getClients()) {
            existing.send(Message.join(userName));
        }

        appendText(
            "[" + roomName + "] " + userName
            + " joined. Total: " + room.getClients().size()
        );

        return true;
    }

    // 클라이언트 퇴장
    synchronized void removeClient(ClientHandler client) {
        Room room = client.getRoom();

        if (room == null) {
            return;
        }

        room.removeClient(client);
        client.setRoom(null);

        for (ClientHandler existing : room.getClients()) {
            existing.send(Message.leave(client.getUserName()));
        }

        appendText(
            "[" + room.getRoomName() + "] "
            + client.getUserName() + " left."
        );

        // 빈 방 삭제
        if (room.isEmpty()) {
            rooms.remove(room.getRoomName());
            appendText("Room deleted: " + room.getRoomName());
        }
    }

    // 메시지 처리
    synchronized void handle(Message message, ClientHandler sender) {
        if (message == null || sender == null) {
            return;
        }

        Room room = sender.getRoom();

        if (room == null) {
            return;
        }

        switch (message.getType()) {

            case CHANGE -> {
                if (message.getOperation() == null
                        || message.getUndoOperation() == null) {
                    return;
                }

                room.getUndoStack().push(message);
                room.getRedoStack().clear();

                broadcast(room, message.getOperation());
            }

            case UNDO -> {
                Message change = room.getUndoStack().poll();

                if (change != null) {
                    room.getRedoStack().push(change);
                    broadcast(room, change.getUndoOperation());
                }
            }

            case REDO -> {
                Message change = room.getRedoStack().poll();

                if (change != null) {
                    room.getUndoStack().push(change);
                    broadcast(room, change.getOperation());
                }
            }

            case CURSOR_MOVE -> {
                Message cursorMessage = Message.cursorApply(
                    sender.getUserName(),
                    message.getX(),
                    message.getY()
                );

                for (ClientHandler client : room.getClients()) {
                    if (client != sender) {
                        client.send(cursorMessage);
                    }
                }
            }
            case CHAT -> {
                if (message.getChatText() == null
                        || message.getChatText().isBlank()) {
                    return;
                }

                String targetName = message.getTargetName();

                Message chatMessage = Message.chat(
                    sender.getUserName(),
                    message.getChatText().trim(),
                    targetName
                );
                // 일반 채팅
                if (targetName == null) {
                    for (ClientHandler client : room.getClients()) {
                        client.send(chatMessage);
                    }
                }
                // 귓속말
                else {
                    // 자기 자신에게 귓속말 금지
                    if (targetName.isBlank()
                            || targetName.equalsIgnoreCase(sender.getUserName())) {
                        return;
                    }
                    ClientHandler target = null;
                    // 같은 방에 있는 수신자인지 확인
                    for (ClientHandler client : room.getClients()) {
                        if (client.getUserName().equalsIgnoreCase(targetName)) {
                            target = client;
                            break;
                        }
                    }
                    // 존재하지 않는 사용자라면 무시
                    if (target == null) {
                        return;
                    }
                    // 발신자와 수신자에게만 전달
                    sender.send(chatMessage);
                    target.send(chatMessage);
                }
            }
            case TRANSFER_OWNER -> {
                // 현재 방장만 위임 가능
                if (room.getOwner() != sender) {
                    return;
                }
                String targetName = message.getTargetName();
                if (targetName == null || targetName.isBlank()) {
                    return;
                }
                ClientHandler target = null;
                // 같은 방에 있는 참여자인지 확인
                for (ClientHandler client : room.getClients()) {
                    if (client.getUserName().equalsIgnoreCase(targetName)) {
                        target = client;
                        break;
                    }
                }
                if (target == null || target == sender) {
                    return;
                }

                if (room.transferOwner(sender, target)) {
                    Message ownerChanged =
                        Message.ownerChanged(target.getUserName());

                    // 방의 모든 참여자에게 변경 사실 전달
                    for (ClientHandler client : room.getClients()) {
                        client.send(ownerChanged);
                    }

                    appendText(
                        "[" + room.getRoomName() + "] "
                        + sender.getUserName() + " transferred ownership to "
                        + target.getUserName()
                    );
                }
            }
            default -> {
            }
        }
    }

    // 해당 방에만 작업 전달
    private void broadcast(Room room, Operation operation) {

        switch (operation.getKind()) {
            case ADD, UPDATE ->
                room.getCurrentObjects().put(
                    operation.getObjectId(),
                    operation.toSnapshot()
                );

            case REMOVE ->
                room.getCurrentObjects().remove(operation.getObjectId());
        }

        Message message = Message.apply(operation);

        for (ClientHandler client : room.getClients()) {
            client.send(message);
        }
    }

    private void appendText(String str) {
        SwingUtilities.invokeLater(() -> {
            textArea.append(str + "\n");
            textArea.setCaretPosition(
                textArea.getDocument().getLength()
            );
        });
    }
}