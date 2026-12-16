package client.network.handler;

import client.core.OperationApplier;
import client.network.ClientMessageHandler;
import client.ui.MainFrame;
import common.Message;

/*
 * 서버에서 전달받은 사용자 입장(JOIN) 메시지를 처리하는 핸들러.
 * 새로 입장한 사용자를 참여자 목록에 추가한다.
 */
public class JoinHandler implements ClientMessageHandler {

    /*
     * 처리할 메시지 타입을 반환한다.
     *
     * @return JOIN 메시지 타입
     */
    public Message.Type getType() {
        return Message.Type.JOIN;
    }

    /*
     * 입장 메시지에 포함된 사용자 정보를 참여자 목록에 반영한다.
     *
     * @param message 수신한 사용자 입장 메시지
     * @param frame   클라이언트 메인 화면
     * @param applier 작업 내용을 객체 목록에 적용하는 객체
     */
    public void handle(Message message, MainFrame frame,
                       OperationApplier applier) {

        // 새로 입장한 사용자의 이름을 참여자 목록에 추가
        frame.addParticipant(message.getUserName());
    }
}