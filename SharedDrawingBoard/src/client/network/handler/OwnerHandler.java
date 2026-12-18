package client.network.handler;

import client.core.OperationApplier;
import client.network.ClientMessageHandler;
import client.ui.MainFrame;
import common.Message;

/*
 * 서버에서 전달받은 방장 변경(OWNER_CHANGED) 메시지를 처리하는 핸들러.
 * 변경된 방장 정보를 메인 화면에 반영한다.
 */
public class OwnerHandler implements ClientMessageHandler {

    /*
     * 처리할 메시지 타입을 반환한다.
     *
     * @return OWNER_CHANGED 메시지 타입
     */
    public Message.Type getType() {
        return Message.Type.OWNER_CHANGED;
    }

    /*
     * 변경된 방장 정보를 화면에 업데이트한다.
     *
     * @param message 수신한 방장 변경 메시지
     * @param frame   클라이언트 메인 화면
     * @param applier 작업 내용을 객체 목록에 적용하는 객체
     */
    public void handle(Message message, MainFrame frame,
                       OperationApplier applier) {

        // 메시지에 포함된 사용자 이름을 새로운 방장으로 설정
        frame.setOwner(message.getUserName());
    }
}