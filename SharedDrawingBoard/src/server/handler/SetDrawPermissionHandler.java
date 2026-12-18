package server.handler;

import common.Message;
import server.ClientConnection;
import server.ServerMessageHandler;
import server.room.Room;
import server.MessageHandlerContext;

/*
 * 방장의 요청에 따라 특정 참여자의 그리기 권한을 변경하는 핸들러
 */
public class SetDrawPermissionHandler implements ServerMessageHandler {

    // 이 핸들러가 처리할 메시지 종류를 반환
    @Override
    public Message.Type getType() {
        return Message.Type.SET_DRAW_PERMISSION;
    }

    /*
     * 클라이언트가 요청한 개별 그리기 권한 변경을 처리하는 메서드
     */
    @Override
    public void handle(
            Message message,
            ClientConnection sender,
            Room room,
            MessageHandlerContext context) {

        // 방에서 그리기 권한 변경을 시도
        // sender: 요청을 보낸 사용자
        // getTargetName(): 권한을 변경할 대상 사용자
        // isDrawAllowed(): 변경할 권한 (true: 허용, false: 금지)
        if (room.setDrawPermission(
                sender,
                message.getTargetName(),
                message.isDrawAllowed())) {

            // 권한 변경에 성공하면 변경된 규칙 상태를 방의 모든 클라이언트에게 전달
            context.broadcastRuleState(
                room,
                Message.Type.DRAW_PERMISSION_CHANGED,
                room.getRuleState()
            );
        }
    }
}