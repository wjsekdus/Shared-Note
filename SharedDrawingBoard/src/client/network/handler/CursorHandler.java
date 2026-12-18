package client.network.handler;

import client.core.OperationApplier;
import client.network.ClientMessageHandler;
import client.ui.MainFrame;
import common.Message;

/*
 * 서버에서 전달받은 원격 커서 위치(CURSOR_APPLY) 메시지를 처리하는 핸들러.
 * 다른 사용자의 커서 위치를 메인 화면에 반영한다.
 */
public class CursorHandler implements ClientMessageHandler {

    /*
     * 처리할 메시지 타입을 반환한다.
     *
     * @return CURSOR_APPLY 메시지 타입
     */
    public Message.Type getType() {
        return Message.Type.CURSOR_APPLY;
    }

    /*
     * 수신한 사용자의 커서 위치를 화면에 업데이트한다.
     *
     * @param message 수신한 커서 위치 메시지
     * @param frame   클라이언트 메인 화면
     * @param applier 작업 내용을 객체 목록에 적용하는 객체
     */
    public void handle(Message message, MainFrame frame,
                       OperationApplier applier) {

        // 사용자 이름과 커서 좌표를 전달하여 원격 커서 위치 갱신
        frame.updateRemoteCursor(
            message.getUserName(),
            message.getX(),
            message.getY(),
            message.getCursorTool()
        );
    }
}