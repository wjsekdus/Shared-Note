package server.handler;

import common.Message;
import server.ClientConnection;
import server.ServerMessageHandler;
import server.room.Room;
import server.MessageHandlerContext;

/*
 * 클라이언트의 마우스 커서 위치를 다른 참여자들에게 전달하는 핸들러
 */
public class CursorMoveHandler implements ServerMessageHandler {

    // 이 핸들러가 처리할 메시지 종류를 반환
    @Override
    public Message.Type getType() {
        return Message.Type.CURSOR_MOVE;
    }

    /*
     * 클라이언트가 보낸 커서 위치 정보를 다른 클라이언트들에게 전달
     */
    @Override
    public void handle(
            Message message,
            ClientConnection sender,
            Room room,
            MessageHandlerContext context) {

        // 커서 위치 정보에 보낸 사용자의 이름을 추가하여 메시지 생성
        // 다른 클라이언트가 누구의 커서인지 구분할 수 있도록 함
        Message cursorMessage = Message.cursorApply(
            sender.getUserName(),
            message.getX(),
            message.getY(),
            message.getCursorTool()
        );

        // 현재 방에 참여한 모든 클라이언트 확인
        for (ClientConnection client : room.getClients()) {

            // 커서를 움직인 본인에게는 다시 전송하지 않음
            if (client != sender) {
                // 나머지 클라이언트에게 커서 위치 정보 전송
                client.send(cursorMessage);
            }
        }
    }
}