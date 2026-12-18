package server.rule;

import java.util.LinkedHashSet;
import java.util.Set;

import common.DrawingPermissionConfig;
import common.RuleState;
import server.ClientConnection;
import server.room.Room;

/*
 * 승인된 사용자만 그림을 그릴 수 있도록 관리하는 규칙
 * 허용된 사용자 목록을 관리하고, 사용자의 그리기 가능 여부를 판단
 */
public class DrawingPermissionRule implements PermissionManageableRule {

    // 이 규칙이 적용되는 방
    private final Room room;

    // 그리기가 허용된 사용자 이름을 저장하는 Set
    // LinkedHashSet을 사용하여 중복을 방지하고 등록 순서를 유지
    private final Set<String> allowedUsers = new LinkedHashSet<>();

    // 생성자: 규칙이 적용될 방을 전달받아 저장
    public DrawingPermissionRule(Room room) {
        this.room = room;
    }

    // 규칙 시작 시 방장만 허용
    @Override
    public synchronized void start() {

        // 기존 허용 목록 초기화
        allowedUsers.clear();

        // 현재 방장 확인
        ClientConnection owner = room.getOwner();

        // 방장이 존재하면 허용 목록에 추가
        if (owner != null) {
            allowedUsers.add(owner.getUserName());
        }
    }

    // 규칙 종료 시 허용 목록 초기화
    @Override
    public synchronized void stop() {
        allowedUsers.clear();
    }

    /*
     * 특정 사용자가 그림을 그릴 수 있는지 확인
     */
    @Override
    public synchronized boolean canDraw(ClientConnection client) {

        // 사용자 정보가 없으면 그리기 불가
        if (client == null) {
            return false;
        }

        // 현재 방장은 항상 그리기 허용
        if (client == room.getOwner()) {
            return true;
        }

        // 허용 목록에 사용자 이름이 있는지 확인
        return containsUser(client.getUserName());
    }

    // 새 참가자는 기본적으로 그리기 금지
    @Override
    public synchronized void onClientJoined(ClientConnection client) {

        // 새 참가자가 존재하고 현재 방장이 아니라면
        if (client != null
                && client != room.getOwner()) {

            // 허용 목록에서 제거하여 그리기를 금지
            removeUser(client.getUserName());
        }
    }

    // 사용자가 방을 나가면 허용 목록에서도 제거
    @Override
    public synchronized void onClientLeft(ClientConnection client) {

        if (client != null) {
            removeUser(client.getUserName());
        }
    }

    /*
     * 특정 사용자의 그리기 권한을 변경
     * userName: 권한을 변경할 사용자 이름
     * allowed: true면 허용, false면 금지
     */
    @Override
    public synchronized boolean setDrawPermission(
            String userName, boolean allowed) {

        // 사용자 이름이 없거나 비어 있으면 변경 불가
        if (userName == null || userName.isBlank()) {
            return false;
        }

        // 권한을 변경할 사용자 검색
        ClientConnection target = null;

        // 현재 방에 참여 중인 사용자들을 확인
        for (ClientConnection client : room.getClients()) {

            // 대소문자를 구분하지 않고 이름이 일치하는 사용자 검색
            if (client.getUserName().equalsIgnoreCase(userName)) {
                target = client;
                break;
            }
        }

        // 해당 사용자가 방에 없으면 변경 불가
        if (target == null) {
            return false;
        }

        // 방장의 권한은 변경할 수 없음
        if (target == room.getOwner()) {
            return false;
        }

        // 허용 요청이면 허용 목록에 추가
        if (allowed) {
            allowedUsers.add(target.getUserName());
        } else {

            // 금지 요청이면 허용 목록에서 제거
            removeUser(target.getUserName());
        }

        // 권한 변경 성공
        return true;
    }

    /*
     * 허용 목록에 특정 사용자가 포함되어 있는지 확인
     * 사용자 이름의 대소문자는 구분하지 않음
     */
    private boolean containsUser(String userName) {
        return allowedUsers.stream()
            .anyMatch(name -> name.equalsIgnoreCase(userName));
    }

    /*
     * 허용 목록에서 특정 사용자를 제거
     * 사용자 이름의 대소문자는 구분하지 않음
     */
    private void removeUser(String userName) {
        allowedUsers.removeIf(
            name -> name.equalsIgnoreCase(userName)
        );
    }

    /*
     * 현재 규칙 상태를 반환
     * 클라이언트에게 어떤 규칙이 적용되어 있고
     * 어떤 사용자가 그림을 그릴 수 있는지 전달하는 데 사용
     */
    @Override
    public synchronized RuleState getState() {

        // 방장이 위임된 경우에도 새 방장은 허용 목록에 포함
        ClientConnection owner = room.getOwner();

        if (owner != null) {
            allowedUsers.add(owner.getUserName());
        }

        // 현재 규칙 설정과 허용된 사용자 목록을 담아 반환
        return new RuleState(
            new DrawingPermissionConfig(),
            null,
            allowedUsers.toArray(new String[0])
        );
    }

}