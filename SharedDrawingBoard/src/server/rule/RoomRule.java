package server.rule;

import common.RuleState;
import server.ClientConnection;

/*
 * 방에 적용되는 규칙들이 공통으로 구현해야 하는 인터페이스
 * 규칙의 시작과 종료, 그리기 권한 확인, 참가자 변경 및 상태 조회 기능 정의
 */
public interface RoomRule {

    // 규칙을 시작할 때 실행할 작업
    void start();

    // 규칙을 종료할 때 실행할 작업
    void stop();

    // 특정 사용자가 현재 그림을 그릴 수 있는지 확인
    boolean canDraw(ClientConnection client);

    // 새로운 사용자가 방에 참여했을 때 실행할 작업
    void onClientJoined(ClientConnection client);

    // 사용자가 방에서 나갔을 때 실행할 작업
    void onClientLeft(ClientConnection client);

    // 현재 규칙의 상태 정보를 반환
    RuleState getState();

}