package client.network.handler;

import client.core.OperationApplier;
import client.network.ClientMessageHandler;
import client.ui.MainFrame;
import common.Message;

/*
 * 서버에서 전달받은 규칙 상태 관련 메시지를 처리하는 핸들러.
 * 턴 변경, 그리기 권한 변경 등의 규칙 상태를 화면에 반영한다.
 */
public class RuleStateHandler implements ClientMessageHandler {

    // 처리할 메시지 타입
    private final Message.Type type;

    /*
     * 처리할 메시지 타입을 전달받아 초기화한다.
     *
     * @param type 처리할 메시지 타입
     */
    public RuleStateHandler(Message.Type type) {
        this.type = type;
    }

    /*
     * 해당 핸들러가 처리할 메시지 타입을 반환한다.
     *
     * @return 처리할 메시지 타입
     */
    public Message.Type getType() {
        return type;
    }

    /*
     * 수신한 메시지에 포함된 규칙 상태를 메인 화면에 반영한다.
     *
     * @param message 수신한 규칙 상태 메시지
     * @param frame   클라이언트 메인 화면
     * @param applier 작업 내용을 객체 목록에 적용하는 객체
     */
    public void handle(Message message, MainFrame frame,
                       OperationApplier applier) {

        // 메시지에 포함된 규칙 상태를 화면에 업데이트
        frame.setRuleState(message.getRuleState());
    }
}