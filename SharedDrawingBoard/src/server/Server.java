package server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import common.Message;
import common.Operation;

/**
 * 공유 낙서장 서버. 모든 작업에 순서를 매겨 모든 클라이언트에 전달하고,
 * 공용 Undo/Redo 스택을 하나만 관리해 누가 했든 가장 최근 작업부터 되돌린다.
 * 실행: 이 클래스를 Run As > Java Application. 포트는 첫 번째 인자로 바꿀 수 있다(기본 Message.PORT).
 */
public class Server {

    private final List<ClientHandler> clients = new ArrayList<>();
    /** 지금까지 보낸 작업 전체. 나중에 접속한 클라이언트가 이것을 순서대로 반영해 같은 화면을 만든다. */
    private final List<Operation> appliedOperations = new ArrayList<>();
    /** CHANGE 메시지(작업 + 되돌릴 작업)를 그대로 쌓는다. */
    private final Deque<Message> undoStack = new ArrayDeque<>();
    private final Deque<Message> redoStack = new ArrayDeque<>();

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : Message.PORT;
        new Server().run(port);
    }

    private void run(int port) throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("서버 시작: 포트 " + port);
            while (true) {
                Socket socket = serverSocket.accept();
                System.out.println("접속: " + socket.getRemoteSocketAddress());
                new Thread(new ClientHandler(socket, this), "client-" + socket.getPort()).start();
            }
        }
    }

    /** 새 클라이언트에게 지금까지의 작업을 먼저 보낸 뒤 전달 대상에 추가한다. */
    synchronized void addClient(ClientHandler client) {
        for (Operation operation : appliedOperations) {
            client.send(Message.apply(operation));
        }
        clients.add(client);
    }

    synchronized void removeClient(ClientHandler client) {
        clients.remove(client);
    }

    /**
     * 클라이언트 메시지를 처리한다. synchronized이므로 여러 클라이언트의 메시지가
     * 동시에 와도 하나씩 처리되고, 모든 클라이언트가 같은 순서로 작업을 받는다.
     */
    synchronized void handle(Message message) {
        switch (message.getType()) {
            case CHANGE -> {
                if (message.getOperation() == null || message.getUndoOperation() == null) {
                    return;
                }
                undoStack.push(message);
                redoStack.clear();
                broadcast(message.getOperation());
            }
            case UNDO -> {
                Message change = undoStack.poll();
                if (change != null) {
                    redoStack.push(change);
                    broadcast(change.getUndoOperation());
                }
            }
            case REDO -> {
                Message change = redoStack.poll();
                if (change != null) {
                    undoStack.push(change);
                    broadcast(change.getOperation());
                }
            }
            default -> {
                // APPLY는 서버가 보내는 메시지이므로 클라이언트가 보내면 무시한다.
            }
        }
    }

    private void broadcast(Operation operation) {
        appliedOperations.add(operation);
        Message message = Message.apply(operation);
        for (ClientHandler client : clients) {
            client.send(message);
        }
    }
}
