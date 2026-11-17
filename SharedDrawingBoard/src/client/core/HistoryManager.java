package client.core;

import client.network.ServerConnection;
import common.Command;
import common.Message;

/**
 * 작업 실행과 공용 실행 취소/다시 실행 요청을 서버로 보낸다.
 * Undo/Redo 스택은 서버(server.Server)에 하나만 있어, 누가 했든 가장 최근 작업부터 되돌린다.
 * 실제 화면 반영은 서버가 모두에게 보낸 APPLY 메시지를 OperationApplier가 처리할 때 일어난다.
 */
public class HistoryManager {

    private final ServerConnection connection;

    public HistoryManager(ServerConnection connection) {
        this.connection = connection;
    }

    /** 새 작업을 서버에 보낸다. 서버가 공용 스택에 기록하고 Redo 기록을 비운 뒤 모두에게 전달한다. */
    public void executeCommand(Command command) {
        connection.send(Message.change(command.getOperation(), command.getUndoOperation()));
    }

    /** 공용 기록의 가장 최근 작업 취소를 요청한다. 기록이 없으면 서버가 무시한다. */
    public void undo() {
        connection.send(Message.undo());
    }

    /** 가장 최근에 취소된 작업의 다시 실행을 요청한다. 기록이 없으면 서버가 무시한다. */
    public void redo() {
        connection.send(Message.redo());
    }
}
