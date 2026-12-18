package server.rule;

import java.util.function.BiConsumer;

import common.GeneralConfig;
import common.Message;
import common.RuleConfig;
import common.RuleState;
import server.ClientConnection;
import server.room.Room;

/*
 * 방에 적용된 규칙을 관리하는 클래스
 * 규칙 변경, 그리기 가능 여부 확인, 참가자 변경 처리 등을 담당
 */
public class RuleManager {

    // 규칙이 적용되는 방
    private final Room room;

    // 규칙 상태가 변경되었을 때 알림을 전달할 함수
    private final BiConsumer<Message.Type, RuleState> stateListener;

    // 현재 방에 적용되어 있는 규칙 객체
    private RoomRule currentRule;

    // 현재 방에 적용되어 있는 규칙 설정 정보
    private RuleConfig currentConfig;

    // 생성자: 규칙을 관리할 방과 상태 변경 알림 함수를 전달받음
    public RuleManager(
            Room room,
            BiConsumer<Message.Type, RuleState> stateListener) {

        this.room = room;
        this.stateListener = stateListener;

    }

    /*
     * 방에 적용된 규칙을 변경하는 메서드
     * 기존 규칙을 종료하고 새로운 규칙을 적용
     */
    public synchronized void changeRule(RuleConfig config) {

        // 기존 규칙이 있다면 종료
        if (currentRule != null) {

            currentRule.stop();
            currentRule = null;
        }

        // 새로운 규칙 설정 저장
        currentConfig = config;

        // 자유 그리기 규칙이면 별도의 규칙 객체를 만들지 않음
        if (config instanceof GeneralConfig) {
            return;
        }

        // 설정 정보에 맞는 규칙 객체 생성
        currentRule = RuleFactory.create(config, room, stateListener);

        // 새 규칙 시작
        currentRule.start();
    }

    /*
     * 특정 사용자가 현재 그림을 그릴 수 있는지 확인
     * 적용된 규칙이 없으면 누구나 그릴 수 있음
     */
    public synchronized boolean canDraw(ClientConnection client) {
        return currentRule == null || currentRule.canDraw(client);
    }

    /*
     * 새로운 사용자가 방에 참여했을 때 규칙에 알림
     */
    public synchronized void onClientJoined(ClientConnection client) {

        // 적용된 규칙이 있을 때만 참가 사실 전달
        if (currentRule != null) {
            currentRule.onClientJoined(client);
        }
    }

    /*
     * 사용자가 방에서 나갔을 때 규칙에 알림
     */
    public synchronized void onClientLeft(ClientConnection client) {

        // 적용된 규칙이 있을 때만 퇴장 사실 전달
        if (currentRule != null) {
            currentRule.onClientLeft(client);
        }
    }

    /*
     * 특정 사용자의 그리기 권한 변경
     * 권한을 개별적으로 관리할 수 있는 규칙에서만 처리 가능
     */
    public synchronized boolean setDrawPermission(
            String userName, boolean allowed) {

        // 현재 규칙이 PermissionManageableRule을 구현하지 않았다면 변경 불가
        // 패턴 매칭을 통해 해당 객체를 rule 변수에 저장
        if (!(currentRule instanceof PermissionManageableRule rule)) {
            return false;
        }

        // 해당 규칙 객체에 권한 변경 요청 전달
        return rule.setDrawPermission(userName, allowed);
    }

    // 현재 적용된 규칙의 설정 정보 반환
    public synchronized RuleConfig getConfig() {
        return currentConfig;
    }

    /*
     * 현재 규칙의 상태 반환
     * 적용된 규칙이 없다면 규칙이 없는 상태를 반환
     */
    public synchronized RuleState getState() {

        // 현재 규칙 객체가 없으면 자유 그리기 상태 반환
        if (currentRule == null) {
            return new RuleState(null, null, new String[0]);
        }

        // 현재 규칙 객체에 상태 정보 요청
        return currentRule.getState();
    }

    /*
     * 현재 적용된 규칙을 종료하고 관리 상태 초기화
     */
    public synchronized void stop() {

        // 종료할 규칙이 존재하는 경우
        if (currentRule != null) {

            // 규칙 종료 처리
            currentRule.stop();

            // 현재 규칙 객체와 설정 정보 초기화
            currentRule = null;
            currentConfig = null;
        }
    }

}