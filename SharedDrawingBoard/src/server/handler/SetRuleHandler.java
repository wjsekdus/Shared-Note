package server.handler;

import common.Message;
import server.ClientConnection;
import server.ServerMessageHandler;
import server.room.Room;
import server.MessageHandlerContext;

/*
 * 방장이 요청한 방의 그리기 규칙 변경을 처리하는 핸들러
 */
public class SetRuleHandler implements ServerMessageHandler {

    // 이 핸들러가 처리할 메시지 종류를 반환
    @Override
    public Message.Type getType() {
        return Message.Type.SET_RULE;
    }

    /*
     * 클라이언트가 요청한 그리기 규칙 변경을 처리하는 메서드
     */
    @Override
    public void handle(
            Message message,
            ClientConnection sender,
            Room room,
            MessageHandlerContext context) {

        // 방에서 규칙 변경을 시도
        // sender: 규칙 변경을 요청한 사용자
        // getRuleConfig(): 새로 적용할 규칙 설정
        if (room.setRule(sender, message.getRuleConfig())) {

            // 규칙 변경에 성공하면 방에 참여한 모든 클라이언트에게 변경된 규칙 전달
            for (ClientConnection client : room.getClients()) {
                client.send(
                    Message.ruleChanged(message.getRuleConfig())
                );
            }

            // 변경된 규칙의 현재 상태를 방에 있는 모든 클라이언트에게 전달
            context.broadcastRuleState(
                room,
                Message.Type.RULE_STATE,
                room.getRuleState()
            );
        }
    }
}