package server.handler;

import common.Message;
import server.ClientConnection;
import server.ServerMessageHandler;
import server.room.Room;
import server.MessageHandlerContext;

/*
 * 클라이언트가 보낸 그리기 작업(객체 추가, 삭제, 수정)을 처리하는 핸들러
 */
public class ChangeHandler implements ServerMessageHandler {

    // 이 핸들러가 처리할 메시지 종류를 반환
    @Override
    public Message.Type getType() {
        return Message.Type.CHANGE;
    }

    /*
     * 클라이언트가 요청한 그리기 작업을 처리하는 메서드
     */
    @Override
    public void handle(
            Message message,
            ClientConnection sender,
            Room room,
            MessageHandlerContext context) {

        // 해당 클라이언트에게 그리기 권한이 없으면 작업을 처리하지 않음
        if (!room.canDraw(sender)) {
            return;
        }

        // 작업 내용이나 실행 취소에 사용할 작업 내용이 없으면 처리하지 않음
        if (message.getOperation() == null
                || message.getUndoOperation() == null) {
            return;
        }

        // 작업을 실행 취소할 때 사용할 수 있도록 실행 취소 스택에 메시지 저장
        room.getUndoStack().push(message);

        // 새로운 작업이 발생했으므로 다시 실행 스택 초기화
        // 이전에 실행 취소했던 작업을 다시 실행할 수 없게 함
        room.getRedoStack().clear();

        // 작업 내용을 방에 있는 모든 클라이언트에게 전송
        // 각 클라이언트는 전달받은 작업을 자신의 화면에 반영
        context.broadcastOperation(
            room, message.getOperation()
        );
    }
}