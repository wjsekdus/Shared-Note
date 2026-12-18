package server;

import common.Message;
import server.room.Room;

/*
 * 서버가 수신한 메시지를 처리하는 핸들러의 공통 인터페이스
 * 각 메시지 종류에 맞는 핸들러가 이 인터페이스를 구현
 */
public interface ServerMessageHandler {

    // 이 핸들러가 처리할 메시지 종류를 반환
    Message.Type getType();

    /*
     * 클라이언트가 보낸 메시지를 실제로 처리하는 메서드
     *
     * message: 클라이언트가 보낸 메시지
     * sender: 메시지를 보낸 클라이언트의 연결 정보
     * room: 메시지를 보낸 클라이언트가 속한 방
     * context: 메시지 처리에 필요한 공통 기능을 제공하는 객체
     */
    void handle(
        Message message,
        ClientConnection sender,
        Room room,
        MessageHandlerContext context
    );
}