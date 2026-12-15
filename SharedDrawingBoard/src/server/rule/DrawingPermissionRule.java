
package server.rule;

import java.util.LinkedHashSet;
import java.util.Set;

import common.DrawingPermissionConfig;
import common.RuleState;
import server.ClientHandler;
import server.Room;

public class DrawingPermissionRule implements PermissionManageableRule {

    private final Room room;
    private final Set<String> allowedUsers = new LinkedHashSet<>();

    public DrawingPermissionRule(Room room) {
        this.room = room;
    }

    // 규칙 시작 시 방장만 허용
    @Override
    public synchronized void start() {
        allowedUsers.clear();

        ClientHandler owner = room.getOwner();

        if (owner != null) {
            allowedUsers.add(owner.getUserName());
        }
    }

    @Override
    public synchronized void stop() {
        allowedUsers.clear();
    }

    @Override
    public synchronized boolean canDraw(ClientHandler client) {
        if (client == null) {
            return false;
        }

        // 현재 방장은 항상 그리기 허용
        if (client == room.getOwner()) {
            return true;
        }

        return containsUser(client.getUserName());
    }

    // 새 참가자는 기본적으로 그리기 금지
    @Override
    public synchronized void onClientJoined(ClientHandler client) {
        if (client != null
                && client != room.getOwner()) {
            removeUser(client.getUserName());
        }
    }

    @Override
    public synchronized void onClientLeft(ClientHandler client) {
        if (client != null) {
            removeUser(client.getUserName());
        }
    }

    @Override
    public synchronized boolean setDrawPermission(
            String userName, boolean allowed) {

        if (userName == null || userName.isBlank()) {
            return false;
        }

        ClientHandler target = null;

        for (ClientHandler client : room.getClients()) {
            if (client.getUserName().equalsIgnoreCase(userName)) {
                target = client;
                break;
            }
        }

        if (target == null) {
            return false;
        }

        // 방장의 권한은 변경할 수 없음
        if (target == room.getOwner()) {
            return false;
        }

        if (allowed) {
            allowedUsers.add(target.getUserName());
        } else {
            removeUser(target.getUserName());
        }

        return true;
    }

    private boolean containsUser(String userName) {
        return allowedUsers.stream()
            .anyMatch(name -> name.equalsIgnoreCase(userName));
    }

    private void removeUser(String userName) {
        allowedUsers.removeIf(
            name -> name.equalsIgnoreCase(userName)
        );
    }

    @Override
    public synchronized RuleState getState() {

        // 방장이 위임된 경우에도 새 방장은 허용 목록에 포함
        ClientHandler owner = room.getOwner();

        if (owner != null) {
            allowedUsers.add(owner.getUserName());
        }

        return new RuleState(
            new DrawingPermissionConfig(),
            null,
            allowedUsers.toArray(new String[0])
        );
    }
}
