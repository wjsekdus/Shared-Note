package client.network.handler;

import client.core.OperationApplier;
import client.network.ClientMessageHandler;
import client.ui.MainFrame;
import common.Message;

/*
 * 서버에서 전달받은 사용자 퇴장(LEAVE) 메시지를 처리하는 핸들러.
 * 퇴장한 사용자를 참여자 목록과 원격 커서 목록에서 제거한다.
 */
public class LeaveHandler implements ClientMessageHandler {

    /*
     * 처리할 메시지 타입을 반환한다.
     *
     * @return LEAVE 메시지 타입
     */
    public Message.Type getType() {
        return Message.Type.LEAVE;
    }

    /*
     * 퇴장한 사용자의 정보를 화면에서 제거한다.
     *
     * @param message 수신한 사용자 퇴장 메시지
     * @param frame   클라이언트 메인 화면
     * @param applier 작업 내용을 객체 목록에 적용하는 객체
     */
    public void handle(Message message, MainFrame frame,
                       OperationApplier applier) {

        // 퇴장한 사용자를 참여자 목록에서 제거
        frame.removeParticipant(message.getUserName());

        // 퇴장한 사용자의 원격 커서 정보 제거
        frame.removeRemoteCursor(message.getUserName());
    }
}