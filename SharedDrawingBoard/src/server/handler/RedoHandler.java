package server.handler;

import common.Message;
import server.ClientConnection;
import server.ServerMessageHandler;
import server.room.Room;
import server.MessageHandlerContext;

/*
 * 실행 취소했던 작업을 다시 실행하는 핸들러
 */
public class RedoHandler implements ServerMessageHandler {

    // 이 핸들러가 처리할 메시지 종류를 반환
    @Override
    public Message.Type getType() {
        return Message.Type.REDO;
    }

    /*
     * 클라이언트가 요청한 다시 실행 작업을 처리하는 메서드
     */
    @Override
    public void handle(
            Message message,
            ClientConnection sender,
            Room room,
            MessageHandlerContext context) {

        // 해당 클라이언트에게 그리기 권한이 없으면 처리하지 않음
        if (!room.canDraw(sender)) {
            return;
        }

        // 다시 실행 스택에서 가장 최근 작업을 꺼냄
        // poll()은 스택이 비어 있으면 null을 반환
        Message change = room.getRedoStack().poll();

        // 다시 실행할 작업이 존재하는 경우
        if (change != null) {

            // 다시 실행한 작업을 실행 취소할 수 있도록 실행 취소 스택에 저장
            room.getUndoStack().push(change);

            // 작업 내용을 방에 있는 모든 클라이언트에게 전송
            // 각 클라이언트는 전달받은 작업을 자신의 화면에 반영
            context.broadcastOperation(
                room, change.getOperation()
            );
        }
    }
}