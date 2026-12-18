package client.network;

import java.util.EnumMap;
import java.util.Map;

import client.core.OperationApplier;
import client.network.handler.*;
import client.ui.MainFrame;
import common.Message;

/*
 * 서버에서 수신한 메시지의 종류에 따라 적절한 핸들러로 전달한다.
 */
public class ClientMessageDispatcher {

    // 메시지 타입별 처리 핸들러를 저장하는 Map
    // EnumMap을 사용하여 Message.Type을 키로 관리
    private final Map<Message.Type, ClientMessageHandler> handlers =
        new EnumMap<>(Message.Type.class);

    // 메시지 처리에 필요한 메인 화면과 작업 적용 객체
    private final MainFrame frame;
    private final OperationApplier applier;

    /*
     * 메시지 처리에 사용할 객체를 전달받고
     * 각 메시지 타입에 대응하는 핸들러를 등록한다.
     *
     * @param frame   클라이언트 메인 화면
     * @param applier 서버에서 받은 작업을 객체에 적용하는 객체
     */
    public ClientMessageDispatcher(
            MainFrame frame,
            OperationApplier applier) {

        this.frame = frame;
        this.applier = applier;

        // 메시지 타입별 핸들러 등록
        register(new ApplyHandler());  // 작업 적용 메시지
        register(new JoinHandler());   // 사용자 입장 메시지
        register(new LeaveHandler());  // 사용자 퇴장 메시지
        register(new BackgroundHandler());
        register(new CursorHandler()); // 사용자 커서 위치 메시지
        register(new ChatHandler());   // 채팅 메시지
        register(new OwnerHandler());  // 방장 변경 메시지

        // 여러 메시지 타입을 동일한 핸들러로 처리
        register(new RuleStateHandler(Message.Type.RULE_STATE));
        register(new RuleStateHandler(Message.Type.TURN_CHANGED));
        register(new RuleStateHandler(Message.Type.DRAW_PERMISSION_CHANGED));
    }

    /*
     * 핸들러가 처리할 메시지 타입을 기준으로 Map에 등록한다.
     *
     * @param handler 등록할 메시지 핸들러
     */
    private void register(ClientMessageHandler handler) {
        handlers.put(handler.getType(), handler);
    }

    /*
     * 수신한 메시지의 타입을 확인하여 해당 핸들러에 처리를 위임한다.
     *
     * @param message 서버에서 수신한 메시지
     */
    public void dispatch(Message message) {

        // 메시지가 null이면 처리하지 않음
        if (message == null) {
            return;
        }

        // 메시지 타입에 해당하는 핸들러 검색
        ClientMessageHandler handler = handlers.get(message.getType());

        // 등록된 핸들러가 있으면 메시지 처리 위임
        if (handler != null) {
            handler.handle(message, frame, applier);
        }
    }
}