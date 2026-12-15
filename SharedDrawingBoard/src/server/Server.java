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
import common.RuleState;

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

    synchronized String[] getRoomNames() {
        return rooms.keySet().toArray(new String[0]);
    }

    synchronized boolean addClient(
            ClientHandler client,
            String userName,
            String roomName,
            boolean createRoom) {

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

            room = new Room(roomName, (type, state) ->
                broadcastRuleState(rooms.get(roomName), type, state)
            );

            rooms.put(roomName, room);

        } else {
            room = rooms.get(roomName);

            if (room == null) {
                client.send(Message.joinRejected());
                return false;
            }
        }

        for (ClientHandler existing : room.getClients()) {
            if (existing.getUserName().equalsIgnoreCase(userName)) {
                client.send(Message.joinRejected());
                return false;
            }
        }

        client.setUserName(userName);
        client.setRoom(room);

        client.send(Message.joinAccepted());

        for (ClientHandler existing : room.getClients()) {
            client.send(Message.join(existing.getUserName()));
        }

        for (Operation operation : room.getCurrentObjects().values()) {
            client.send(Message.apply(operation));
        }

        room.addClient(client);

        client.send(Message.ownerChanged(room.getOwner().getUserName()));
        client.send(Message.ruleState(room.getRuleState()));

        for (ClientHandler existing : room.getClients()) {
            existing.send(Message.join(userName));
        }

        appendText(
            "[" + roomName + "] " + userName
            + " joined. Total: " + room.getClients().size()
        );

        return true;
    }

    synchronized void removeClient(ClientHandler client) {

        Room room = client.getRoom();

        if (room == null) {
            return;
        }

        ClientHandler previousOwner = room.getOwner();

        room.removeClient(client);
        client.setRoom(null);

        for (ClientHandler existing : room.getClients()) {
            existing.send(Message.leave(client.getUserName()));
        }

        if (previousOwner != room.getOwner() && room.getOwner() != null) {
            Message ownerChanged =
                Message.ownerChanged(room.getOwner().getUserName());

            for (ClientHandler existing : room.getClients()) {
                existing.send(ownerChanged);
            }
        }

        if (!room.isEmpty()) {
            broadcastRuleState(
                room, Message.Type.RULE_STATE, room.getRuleState()
            );
        }

        appendText(
            "[" + room.getRoomName() + "] "
            + client.getUserName() + " left."
        );

        if (room.isEmpty()) {
            rooms.remove(room.getRoomName());
            room.close();

            appendText("Room deleted: " + room.getRoomName());
        }
    }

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
                if (!room.canDraw(sender)) {
                    return;
                }

                if (message.getOperation() == null
                        || message.getUndoOperation() == null) {
                    return;
                }

                room.getUndoStack().push(message);
                room.getRedoStack().clear();

                broadcast(room, message.getOperation());
            }

            case UNDO -> {
                if (!room.canDraw(sender)) {
                    return;
                }

                Message change = room.getUndoStack().poll();

                if (change != null) {
                    room.getRedoStack().push(change);
                    broadcast(room, change.getUndoOperation());
                }
            }

            case REDO -> {
                if (!room.canDraw(sender)) {
                    return;
                }

                Message change = room.getRedoStack().poll();

                if (change != null) {
                    room.getUndoStack().push(change);
                    broadcast(room, change.getOperation());
                }
            }

            case SET_RULE -> {
                if (room.setRule(sender, message.getRuleConfig())) {
                    for (ClientHandler client : room.getClients()) {
                        client.send(
                            Message.ruleChanged(room.getRuleConfig())
                        );
                    }

                    broadcastRuleState(
                        room, Message.Type.RULE_STATE, room.getRuleState()
                    );
                }
            }

            case SET_DRAW_PERMISSION -> {
                if (room.setDrawPermission(
                        sender,
                        message.getTargetName(),
                        message.isDrawAllowed())) {

                    broadcastRuleState(
                        room,
                        Message.Type.DRAW_PERMISSION_CHANGED,
                        room.getRuleState()
                    );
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

                if (targetName == null) {
                    for (ClientHandler client : room.getClients()) {
                        client.send(chatMessage);
                    }
                } else {
                    if (targetName.isBlank()
                            || targetName.equalsIgnoreCase(sender.getUserName())) {
                        return;
                    }

                    ClientHandler target = null;

                    for (ClientHandler client : room.getClients()) {
                        if (client.getUserName().equalsIgnoreCase(targetName)) {
                            target = client;
                            break;
                        }
                    }

                    if (target == null) {
                        return;
                    }

                    sender.send(chatMessage);
                    target.send(chatMessage);
                }
            }

            case TRANSFER_OWNER -> {
                if (room.getOwner() != sender) {
                    return;
                }

                String targetName = message.getTargetName();

                if (targetName == null || targetName.isBlank()) {
                    return;
                }

                ClientHandler target = null;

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

    private void broadcastRuleState(
            Room room,
            Message.Type type,
            RuleState state) {

        if (room == null || room.isEmpty()) {
            return;
        }

        Message message;

        switch (type) {
            case TURN_CHANGED ->
                message = Message.turnChanged(state);

            case DRAW_PERMISSION_CHANGED ->
                message = Message.drawPermissionChanged(state);

            default ->
                message = Message.ruleState(state);
        }

        for (ClientHandler client : room.getClients()) {
            client.send(message);
        }
    }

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