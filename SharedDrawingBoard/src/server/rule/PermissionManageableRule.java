package server.rule;

public interface PermissionManageableRule extends RoomRule {
    boolean setDrawPermission(String userName, boolean allowed);
}