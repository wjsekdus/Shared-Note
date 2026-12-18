package server;

import java.util.EnumMap;
import java.util.Map;

import server.handler.*;
import server.room.Room;
import common.Message;
import common.RuleState;

public class ServerMessageDispatcher {

    // 메시지 종류(Message.Type)와 해당 메시지를 처리할 핸들러를 연결하는 Map
    // EnumMap을 사용하여 enum 타입인 Message.Type을 키로 관리
    private final Map<Message.Type, ServerMessageHandler> handlers =
        new EnumMap<>(Message.Type.class);

    // 핸들러들이 공통으로 사용할 기능을 제공하는 객체
    private final MessageHandlerContext context;

    /*
     * 생성자
     * context: 핸들러에 전달할 공통 기능 객체
     * 메시지 종류별 핸들러를 생성하고 등록
     */
    public ServerMessageDispatcher(MessageHandlerContext context) {
        this.context = context;

        // 각 메시지 종류에 맞는 핸들러 등록
        register(new ChangeHandler());
        register(new UndoHandler());
        register(new RedoHandler());
        register(new SetRuleHandler());
        register(new SetDrawPermissionHandler());
        register(new SetBackgroundHandler());
        register(new CursorMoveHandler());
        register(new ChatHandler());
        register(new TransferOwnerHandler());
    }

    /*
     * 핸들러를 Map에 등록하는 메서드
     * 핸들러가 처리할 메시지 종류를 키로 사용
     */
    private void register(ServerMessageHandler handler) {
        handlers.put(handler.getType(), handler);
    }

    /*
     * 클라이언트가 보낸 메시지를 적절한 핸들러에 전달하는 메서드
     */
    public void dispatch(Message message, ClientConnection sender) {

        // 메시지나 송신자 정보가 없으면 처리하지 않음
        if (message == null || sender == null) {
            return;
        }

        // 메시지를 보낸 클라이언트가 속한 방을 가져옴
        Room room = sender.getRoom();

        // 클라이언트가 어떤 방에도 속해 있지 않으면 처리하지 않음
        if (room == null) {
            return;
        }

        // 메시지 종류에 맞는 핸들러를 Map에서 검색
        ServerMessageHandler handler = handlers.get(message.getType());

        // 해당 메시지를 처리할 핸들러가 등록되어 있다면 실행
        if (handler != null) {
            handler.handle(message, sender, room, context);
        }
    }

    /*
     * 방의 규칙 상태가 변경되었을 때 모든 클라이언트에게 전달하는 메서드
     * 실제 전송 작업은 MessageHandlerContext에 위임
     */
    public void broadcastRuleState(
            Room room, Message.Type type, RuleState state) {

        context.broadcastRuleState(room, type, state);
    }
}