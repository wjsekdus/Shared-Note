package server.rule;

import java.util.function.BiConsumer;

import common.DrawingPermissionConfig;
import common.Message;
import common.RuleConfig;
import common.TimedTurnConfig;
import server.room.Room;
import common.RuleState;

/*
 * 규칙 설정에 맞는 RoomRule 객체를 생성하는 팩토리 클래스
 * 어떤 규칙을 사용할지 판단하고 해당 규칙 객체를 만들어 반환
 */
public final class RuleFactory {

    // 외부에서 RuleFactory 객체를 생성하지 못하도록 생성자를 private으로 선언
    private RuleFactory() {
    }

    /*
     * 전달받은 규칙 설정에 맞는 규칙 객체 생성
     * config: 적용할 규칙의 설정 정보
     * room: 규칙을 적용할 방
     * stateListener: 규칙 상태가 변경되었을 때 알림을 전달할 함수
     */
    public static RoomRule create(
            RuleConfig config,
            Room room,
            BiConsumer<Message.Type, RuleState> stateListener) {

        // 시간제 턴 규칙 설정이라면 TimedTurnRule 생성
        // timedConfig에는 TimedTurnConfig로 변환된 설정 정보가 저장됨
        if (config instanceof TimedTurnConfig timedConfig) {
            return new TimedTurnRule(
                room, timedConfig, stateListener
            );
        }

        // 개별 그리기 권한 규칙 설정이라면 DrawingPermissionRule 생성
        if (config instanceof DrawingPermissionConfig) {
            return new DrawingPermissionRule(room);
        }

        // 지원하지 않는 규칙 설정이 전달되면 예외 발생
        throw new IllegalArgumentException("지원하지 않는 규칙입니다.");
    }
}