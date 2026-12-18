
package common;

import java.io.ObjectInputFilter;
import java.io.Serializable;

public final class Message implements Serializable {

    private static final long serialVersionUID = 1L;
    public static final String PORT = "50000";

    public static final ObjectInputFilter INPUT_FILTER =
    	    ObjectInputFilter.Config.createFilter(
    	        "common.Message;common.Message$Type;common.BoardBackground;"
    	        + "common.Operation;common.Operation$Kind;"
    	        + "common.RuleConfig;common.RuleType;"
    	        + "common.GeneralConfig;"
    	        + "common.TimedTurnConfig;"
    	        + "common.TimedTurnConfig$TurnOrder;"
    	        + "common.DrawingPermissionConfig;"
    	        + "common.RuleState;"
    	        + "java.lang.Enum;java.lang.String;"
    	        + "[Ljava.lang.String;!*"
    	    );
    public enum Type {
        ROOM_LIST_REQUEST, ROOM_LIST,
        JOIN, JOIN_ACCEPTED, JOIN_REJECTED,
        CHANGE, UNDO, REDO, APPLY, LEAVE,
        CURSOR_MOVE, CURSOR_APPLY, CHAT,
        SET_BACKGROUND, BACKGROUND_CHANGED,
        TRANSFER_OWNER, OWNER_CHANGED,
        SET_RULE, RULE_STATE,
        TURN_CHANGED,
        SET_DRAW_PERMISSION, DRAW_PERMISSION_CHANGED
    }

    private BoardBackground background;
    private String cursorTool;

    public BoardBackground getBackground() { return background; }
    public String getCursorTool() { return cursorTool; }

    public static Message setBackground(BoardBackground value) {
        Message message = empty(Type.SET_BACKGROUND);
        message.background = value;
        return message;
    }

    public static Message backgroundChanged(BoardBackground value) {
        Message message = empty(Type.BACKGROUND_CHANGED);
        message.background = value;
        return message;
    }

    private final Type type;
    private final Operation operation;
    private final Operation undoOperation;

    private final String userName;
    private final String roomName;
    private final boolean createRoom;
    private final String[] roomNames;

    private final int x;
    private final int y;

    private final String chatText;
    private final String targetName;

    private final RuleConfig ruleConfig;
    private final RuleState ruleState;
    private final boolean drawAllowed;

    private Message(Type type, String userName, String roomName, boolean createRoom,
            String[] roomNames, Operation operation, Operation undoOperation,
            int x, int y, String chatText, String targetName,
            RuleConfig ruleConfig, RuleState ruleState, boolean drawAllowed) {
        this.type = type;
        this.userName = userName;
        this.roomName = roomName;
        this.createRoom = createRoom;
        this.roomNames = roomNames;
        this.operation = operation;
        this.undoOperation = undoOperation;
        this.x = x;
        this.y = y;
        this.chatText = chatText;
        this.targetName = targetName;
        this.ruleConfig = ruleConfig;
        this.ruleState = ruleState;
        this.drawAllowed = drawAllowed;
    }

    private static Message empty(Type type) {
        return new Message(
            type, null, null, false, null,
            null, null, 0, 0, null, null,
            null, null, false
        );
    }
    // 방 리스트 요청
    public static Message roomListRequest() {
        return empty(Type.ROOM_LIST_REQUEST);
    }
    // 방 리스트 전달
    public static Message roomList(String[] roomNames) {
        return new Message(
            Type.ROOM_LIST, null, null, false, roomNames,
            null, null, 0, 0, null, null,
            null, null, false
        );
    }
    // 입장 요청(방 생성)
    public static Message join(
            String userName, String roomName, boolean createRoom) {

        return new Message(
            Type.JOIN, userName, roomName, createRoom, null,
            null, null, 0, 0, null, null,
            null, null, false
        );
    }
    // 입장 요청(방 입장)
    public static Message join(String userName) {
        return new Message(
            Type.JOIN, userName, null, false, null,
            null, null, 0, 0, null, null,
            null, null, false
        );
    }
    // 퇴장
    public static Message leave(String userName) {
        return new Message(
            Type.LEAVE, userName, null, false, null,
            null, null, 0, 0, null, null,
            null, null, false
        );
    }
    // 입장 허락
    public static Message joinAccepted() {
        return empty(Type.JOIN_ACCEPTED);
    }
    // 입장 거절
    public static Message joinRejected() {
        return empty(Type.JOIN_REJECTED);
    }
    // 작업 전달
    public static Message change(
            Operation operation,
            Operation undoOperation) {

        if (operation == null || undoOperation == null) {
            throw new IllegalArgumentException("작업은 null일 수 없습니다.");
        }

        return new Message(
            Type.CHANGE, null, null, false, null,
            operation, undoOperation, 0, 0, null, null,
            null, null, false
        );
    }
    // undo 요청
    public static Message undo() {
        return empty(Type.UNDO);
    }
    // redo 요청
    public static Message redo() {
        return empty(Type.REDO);
    }
    // 작업 적용
    public static Message apply(Operation operation) {
        return new Message(
            Type.APPLY, null, null, false, null,
            operation, null, 0, 0, null, null,
            null, null, false
        );
    }
    // 커서 움직임
    public static Message cursorMove(int x, int y, String tool) {
        Message message = new Message(
            Type.CURSOR_MOVE, null, null, false, null,
            null, null, x, y, null, null,
            null, null, false
        );
        message.cursorTool = tool;
        return message;
    }
    // 커서 위치 전달
    public static Message cursorApply(String userName, int x, int y, String tool) {
        Message message = new Message(
            Type.CURSOR_APPLY, userName, null, false, null,
            null, null, x, y, null, null,
            null, null, false
        );
        message.cursorTool = tool;
        return message;
    }
    // 채팅
    public static Message chat(
            String userName, String chatText, String targetName) {

        return new Message(
            Type.CHAT, userName, null, false, null,
            null, null, 0, 0, chatText, targetName,
            null, null, false
        );
    }
    // 방장 변경 요청
    public static Message transferOwner(String targetName) {
        return new Message(
            Type.TRANSFER_OWNER, null, null, false, null,
            null, null, 0, 0, null, targetName,
            null, null, false
        );
    }
    // 방장 변경 전달
    public static Message ownerChanged(String ownerName) {
        return new Message(
            Type.OWNER_CHANGED, ownerName, null, false, null,
            null, null, 0, 0, null, null,
            null, null, false
        );
    }

    // 규칙 변경 요청
    public static Message setRule(RuleConfig ruleConfig) {
        if (ruleConfig == null) {
            throw new IllegalArgumentException("규칙 설정은 null일 수 없습니다.");
        }

        return new Message(
            Type.SET_RULE, null, null, false, null,
            null, null, 0, 0, null, null,
            ruleConfig, null, false
        );
    }
    // 새 참여자에게 현재 규칙 상태 전달
    public static Message ruleState(RuleState ruleState) {
        if (ruleState == null) {
            throw new IllegalArgumentException("규칙 상태는 null일 수 없습니다.");
        }

        return new Message(
            Type.RULE_STATE, null, null, false, null,
            null, null, 0, 0, null, null,
            null, ruleState, false
        );
    }

    // 시간제 턴 변경 알림
    public static Message turnChanged(RuleState ruleState) {
        if (ruleState == null) {
            throw new IllegalArgumentException("규칙 상태는 null일 수 없습니다.");
        }

        return new Message(
            Type.TURN_CHANGED, null, null, false, null,
            null, null, 0, 0, null, null,
            null, ruleState, false
        );
    }

    // 방장의 개별 그리기 권한 변경 요청
    public static Message setDrawPermission(
            String targetName, boolean allowed) {

        if (targetName == null || targetName.isBlank()) {
            throw new IllegalArgumentException("대상 이름이 올바르지 않습니다.");
        }

        return new Message(
            Type.SET_DRAW_PERMISSION, null, null, false, null,
            null, null, 0, 0, null, targetName,
            null, null, allowed
        );
    }

    // 개별 그리기 권한 변경 알림
    public static Message drawPermissionChanged(RuleState ruleState) {
        if (ruleState == null) {
            throw new IllegalArgumentException("규칙 상태는 null일 수 없습니다.");
        }

        return new Message(
            Type.DRAW_PERMISSION_CHANGED, null, null, false, null,
            null, null, 0, 0, null, null,
            null, ruleState, false
        );
    }

    public Type getType() {
        return type;
    }
    public Operation getOperation() {
        return operation;
    }
    public Operation getUndoOperation() {
        return undoOperation;
    }
    public String getUserName() {
        return userName;
    }
    public String getRoomName() {
        return roomName;
    }
    public boolean isCreateRoom() {
        return createRoom;
    }
    public String[] getRoomNames() {
        return roomNames;
    }
    public int getX() {
        return x;
    }
    public int getY() {
        return y;
    }
    public String getChatText() {
        return chatText;
    }
    public String getTargetName() {
        return targetName;
    }
    public RuleConfig getRuleConfig() {
        return ruleConfig;
    }
    public RuleState getRuleState() {
        return ruleState;
    }
    public boolean isDrawAllowed() {
        return drawAllowed;
    }
}