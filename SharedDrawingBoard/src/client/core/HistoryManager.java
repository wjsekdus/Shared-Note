package client.core;

import client.network.ServerConnection;
import common.Command;
import common.Message;

/*
  undo/redo 요청 메시지 서버로 송신
 */
public class HistoryManager {

    private final ServerConnection connection;

    public HistoryManager(ServerConnection connection) {
        this.connection = connection;
    }

    // 새 작업을 서버에 전송
    public void executeCommand(Command command) {
        connection.send(Message.change(command.getOperation(), command.getUndoOperation()));
    }

    // undo 요청
    public void undo() {
        connection.send(Message.undo());
    }

    // redo 요청
    public void redo() {
        connection.send(Message.redo());
    }
}
