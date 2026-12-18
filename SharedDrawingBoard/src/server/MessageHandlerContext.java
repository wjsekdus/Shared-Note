package server;

import java.util.function.Consumer;

import common.Message;
import common.Operation;
import common.RuleState;
import server.room.Room;

/*
 * 여러 MessageHandler에서 공통으로 사용하는 기능 제공
 * 로그 출력, 작업 전파, 규칙 상태 전파 등의 기능을 담당
 */
public class MessageHandlerContext {

    // 서버 로그를 출력할 때 사용할 함수
    // Consumer<String>은 문자열을 입력받아 처리하는 함수형 인터페이스
    private final Consumer<String> logger;

    /*
     * 생성자
     * logger: 서버 로그를 출력하는 기능을 전달받음
     */
    public MessageHandlerContext(Consumer<String> logger) {
        this.logger = logger;
    }

    // 서버 로그 출력
    public void log(String message) {

        // 전달받은 로그 출력 함수를 실행
        logger.accept(message);
    }

    /*
     * 공유 낙서장의 객체 상태를 갱신하고
     * 해당 작업을 방에 참여 중인 모든 클라이언트에게 전파
     *
     * room: 작업이 발생한 방
     * operation: 객체에 수행할 작업(추가, 수정, 삭제)
     */
    public void broadcastOperation(Room room, Operation operation) {

        // 작업 종류에 따라 서버가 관리하는 현재 객체 목록 갱신
        switch (operation.getKind()) {

            // 객체 추가 또는 수정인 경우
            case ADD, UPDATE ->

                // 객체 ID를 기준으로 현재 객체 상태 저장
                // toSnapshot()을 통해 현재 상태를 ADD 형태의 작업으로 변환
                room.getCurrentObjects().put(
                    operation.getObjectId(),
                    operation.toSnapshot()
                );

            // 객체 삭제인 경우
            case REMOVE ->

                // 현재 객체 목록에서 해당 객체 제거
                room.getCurrentObjects().remove(operation.getObjectId());
        }

        // 작업 내용을 APPLY 메시지로 생성
        Message message = Message.apply(operation);

        // 해당 방에 참여 중인 모든 클라이언트에게 작업 전송
        for (ClientConnection client : room.getClients()) {
            client.send(message);
        }
    }

    /*
     * 방의 규칙 상태를 모든 클라이언트에게 전파
     *
     * room: 규칙 상태를 전달할 방
     * type: 전송할 메시지 종류
     * state: 현재 방의 규칙 상태
     */
    public void broadcastRuleState(
            Room room, Message.Type type, RuleState state) {

        // 방이 존재하지 않거나 참여자가 없다면 전파하지 않음
        if (room == null || room.isEmpty()) {
            return;
        }

        // 전송할 메시지
        Message message;

        // 메시지 종류에 따라 알맞은 메시지 생성
        switch (type) {

            // 시간제 턴이 변경된 경우
            case TURN_CHANGED ->
                message = Message.turnChanged(state);

            // 개별 그리기 권한이 변경된 경우
            case DRAW_PERMISSION_CHANGED ->
                message = Message.drawPermissionChanged(state);

            // 그 외의 경우 일반 규칙 상태 메시지 생성
            default ->
                message = Message.ruleState(state);
        }

        // 해당 방에 참여 중인 모든 클라이언트에게 규칙 상태 전송
        for (ClientConnection client : room.getClients()) {
            client.send(message);
        }
    }

}