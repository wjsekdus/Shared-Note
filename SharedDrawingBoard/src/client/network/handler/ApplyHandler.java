package client.network.handler;

import client.core.OperationApplier;
import client.network.ClientMessageHandler;
import client.ui.MainFrame;
import common.Message;

/*
 * 서버에서 전달받은 작업 적용(APPLY) 메시지를 처리하는 핸들러.
 * 작업 내용을 캔버스에 반영하고 화면을 갱신한다.
 */
public class ApplyHandler implements ClientMessageHandler {

    /*
     * 처리할 메시지 타입을 반환한다.
     *
     * @return APPLY 메시지 타입
     */
    public Message.Type getType() {
        return Message.Type.APPLY;
    }

    /*
     * 서버에서 전달받은 작업을 객체 목록에 적용하고 화면을 다시 그린다.
     *
     * @param message 수신한 작업 적용 메시지
     * @param frame   클라이언트 메인 화면
     * @param applier 작업 내용을 실제 객체에 적용하는 객체
     */
    public void handle(Message message, MainFrame frame,
                       OperationApplier applier) {

        // 메시지에 포함된 작업(Operation)을 객체 목록에 적용
        applier.apply(message.getOperation());

        // 변경된 객체 목록을 바탕으로 화면 갱신
        frame.repaint();
    }
}