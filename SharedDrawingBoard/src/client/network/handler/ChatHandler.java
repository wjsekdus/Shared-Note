package client.network.handler;

import client.core.OperationApplier;
import client.network.ClientMessageHandler;
import client.ui.MainFrame;
import common.Message;

/*
 * 서버에서 전달받은 채팅(CHAT) 메시지를 처리하는 핸들러.
 * 메시지에 포함된 사용자 이름, 채팅 내용, 대상 이름을 채팅 화면에 표시한다.
 */
public class ChatHandler implements ClientMessageHandler {

    /*
     * 처리할 메시지 타입을 반환한다.
     *
     * @return CHAT 메시지 타입
     */
    public Message.Type getType() {
        return Message.Type.CHAT;
    }

    /*
     * 수신한 채팅 메시지를 메인 화면에 추가한다.
     *
     * @param message 수신한 채팅 메시지
     * @param frame   클라이언트 메인 화면
     * @param applier 작업 내용을 객체 목록에 적용하는 객체
     */
    public void handle(Message message, MainFrame frame,
                       OperationApplier applier) {

        // 메시지에 포함된 사용자 이름, 채팅 내용, 대상 이름을 전달하여 채팅 화면 갱신
        frame.addChatMessage(
            message.getUserName(),
            message.getChatText(),
            message.getTargetName()
        );
    }
}