
package common;

import java.io.ObjectInputFilter;
import java.io.Serializable;

public final class Message implements Serializable {

    private static final long serialVersionUID = 1L;
    public static final String PORT = "50000";

    public static final ObjectInputFilter INPUT_FILTER =
        ObjectInputFilter.Config.createFilter(
            "common.Message;common.Message$Type;"
            + "common.Operation;common.Operation$Kind;"
            + "java.lang.Enum;java.lang.String;"
            + "[Ljava.lang.String;!*"
        );

    public enum Type {
        ROOM_LIST_REQUEST, ROOM_LIST,
        JOIN, JOIN_ACCEPTED, JOIN_REJECTED,
        CHANGE, UNDO, REDO, APPLY, LEAVE,
        CURSOR_MOVE, CURSOR_APPLY, CHAT,
        TRANSFER_OWNER, OWNER_CHANGED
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

    private Message(Type type, String userName, 
    		String roomName, boolean createRoom, String[] roomNames, 
    		Operation operation, Operation undoOperation, 
    		int x, int y,
    		String chatText, String targetName) 
    {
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
    }

    private static Message empty(Type type) {
        return new Message(
            type, null, null, false, null,
            null, null, 0, 0, null, null
        );
    }

    public static Message roomListRequest() {
        return empty(Type.ROOM_LIST_REQUEST);
    }

    public static Message roomList(String[] roomNames) {
        return new Message(Type.ROOM_LIST, null, null, false,
            roomNames, null, null, 0, 0, null, null
        );
    }

    public static Message join(String userName, String roomName, boolean createRoom) {
        return new Message(Type.JOIN, userName, roomName, createRoom,
            null, null, null, 0, 0, null, null
        );
    }

    // 기존 참여자 알림용
    public static Message join(String userName) {
        return new Message(Type.JOIN, userName, null, false,
            null, null, null, 0, 0, null, null
        );
    }

    public static Message leave(String userName) {
        return new Message(Type.LEAVE, userName, null, false,
            null, null, null, 0, 0, null, null
        );
    }

    public static Message joinAccepted() {
        return empty(Type.JOIN_ACCEPTED);
    }

    public static Message joinRejected() {
        return empty(Type.JOIN_REJECTED);
    }

    public static Message change(
        Operation operation,
        Operation undoOperation
    ) {
        if (operation == null || undoOperation == null) {
            throw new IllegalArgumentException("작업은 null일 수 없습니다.");
        }

        return new Message(
            Type.CHANGE, null, null, false, null,
            operation, undoOperation, 0, 0, null, null
        );
    }

    public static Message undo() {
        return empty(Type.UNDO);
    }

    public static Message redo() {
        return empty(Type.REDO);
    }

    public static Message apply(Operation operation) {
        return new Message(Type.APPLY, null, null, false, null,
            operation, null, 0, 0, null, null
        );
    }

    public static Message cursorMove(int x, int y) {
        return new Message(Type.CURSOR_MOVE, null, null, false, null,
            null, null, x, y, null, null
        );
    }

    public static Message cursorApply(String userName, int x, int y) {
        return new Message(Type.CURSOR_APPLY, userName, null, false, null,
            null, null, x, y, null, null
        );
    }

    public static Message chat(String userName, String chatText, String targetName) {
        return new Message(Type.CHAT, userName, null, false, null,
            null, null, 0, 0, chatText, targetName
        );
    }
 
    public static Message transferOwner(String targetName) {  // 방장 위임 요청
        return new Message(
            Type.TRANSFER_OWNER, null, null, false, null,
            null, null, 0, 0, null, targetName
        );
    }

    public static Message ownerChanged(String ownerName) {  // 방장 변경 알림
        return new Message(
            Type.OWNER_CHANGED, ownerName, null, false, null,
            null, null, 0, 0, null, null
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
}