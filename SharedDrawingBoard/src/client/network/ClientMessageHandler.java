package client.network;

import client.core.OperationApplier;
import client.ui.MainFrame;
import common.Message;

/*
 * 서버에서 수신한 특정 종류의 메시지를 처리하기 위한 인터페이스.
 * 각 핸들러는 자신이 담당하는 메시지 타입과 처리 방법을 정의한다.
 */
public interface ClientMessageHandler {

    /*
     * 해당 핸들러가 처리할 메시지 타입을 반환한다.
     *
     * @return 처리할 메시지 타입
     */
    Message.Type getType();

    /*
     * 수신한 메시지를 처리한다.
     *
     * @param message 수신한 서버 메시지
     * @param frame   클라이언트 메인 화면
     * @param applier 작업 내용을 객체 목록에 적용하는 객체
     */
    void handle(
        Message message,
        MainFrame frame,
        OperationApplier applier
    );
}