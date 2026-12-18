package server.handler;

import common.Message;
import server.ClientConnection;
import server.ServerMessageHandler;
import server.room.Room;
import server.MessageHandlerContext;

/*
 * 가장 최근에 실행한 작업을 취소하는 핸들러
 */
public class UndoHandler implements ServerMessageHandler {

    // 이 핸들러가 처리할 메시지 종류를 반환
    @Override
    public Message.Type getType() {
        return Message.Type.UNDO;
    }

    /*
     * 클라이언트가 요청한 실행 취소 작업을 처리하는 메서드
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

        // 실행 취소 스택에서 가장 최근 작업을 꺼냄
        // poll()은 스택이 비어 있으면 null을 반환
        Message change = room.getUndoStack().poll();

        // 실행 취소할 작업이 존재하는 경우
        if (change != null) {

            // 취소한 작업을 다시 실행할 수 있도록 다시 실행 스택에 저장
            room.getRedoStack().push(change);

            // 작업을 취소하기 위한 반대 작업을 방의 모든 클라이언트에게 전달
            // 각 클라이언트는 전달받은 작업을 자신의 화면에 반영
            context.broadcastOperation(
                room, change.getUndoOperation()
            );
        }
    }
}