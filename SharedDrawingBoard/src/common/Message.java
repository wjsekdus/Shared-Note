package common;

import java.io.ObjectInputFilter;
import java.io.Serializable;

/*
  메시지(프로토콜)
  클라이언트 -> 서버: CHANGE, UNDO, REDO
  서버 -> 클라이언트: APPLY
 */
public final class Message implements Serializable {  // 해당 클래스의 객체를 바이트로 변환(직렬화)하고, 객체로 복원(역직렬화)할 수 있도록 허용
    private static final long serialVersionUID = 1L;
    public static final String PORT = "50000";  // 서버 기본 포트 번호
    // 역직렬화 허용 목록. 상대가 보낸 바이트로 아무 클래스나 만들어지지 않도록. 
    // ObjectInputStream 보안 대책.(client.network.serverConnection)
    public static final ObjectInputFilter INPUT_FILTER =
            ObjectInputFilter.Config.createFilter("common.Message;common.Message$Type;"
                    + "common.Operation;common.Operation$Kind;"
                    + "java.lang.Enum;java.lang.String;!*");
    
    public enum Type {
        JOIN, JOIN_ACCEPTED, JOIN_REJECTED,
        CHANGE, UNDO, REDO, APPLY, LEAVE,
        CURSOR_MOVE, CURSOR_APPLY,
        CHAT
    }

    private final Type type;
    private final Operation operation;  //CHANGE: 실행할 작업, APPLY: 반영할 작업
    private final Operation undoOperation;  // CHANGE: 실행 취소할 때 반영할 작업
    private final String userName;  // JOIN: 새 참가자 이름, LEAVE: 떠날 참가자 이름
    
    private final int x;
    private final int y;
    
    private final String chatText;
    private final String targetName;
    
    private Message(Type type, String userName) {  // JOIN, LEAVE
        this.type = type;
        this.userName = userName;
        
        this.operation = null;
        this.undoOperation = null;
        this.x = 0;
        this.y = 0;
        this.chatText = null;
        this.targetName = null;
    }
    private Message(Type type, Operation operation, Operation undoOperation) {  //CHANGE, APPLY, UNDO, REDO
        this.type = type;
        this.operation = operation;
        this.undoOperation = undoOperation;
        
        this.userName = null;
        this.x = 0;
        this.y = 0;
        this.chatText = null;
        this.targetName = null;
    }
    private Message(Type type, String userName, int x, int y) {  // CURSOR
        this.type = type;
        this.userName = userName;
        this.x = x;
        this.y = y;
        
        this.operation = null;
        this.undoOperation = null;
        this.chatText = null;
        this.targetName = null;
    }
    private Message(Type type, String userName, String chatText, String targetName) {  // CHAT
        this.type = type;
        this.userName = userName;
        this.chatText = chatText;
        this.targetName = targetName;
        
        this.operation = null;
        this.undoOperation = null; 
        this.x = 0;
        this.y = 0;
    }
    // CHANGE 메시지
    public static Message change(Operation operation, Operation undoOperation) {
        if (operation == null || undoOperation == null) {
            throw new IllegalArgumentException("작업과 실행 취소 작업은 null일 수 없습니다.");
        }
        return new Message(Type.CHANGE, operation, undoOperation);
    }
    // UNDO 메시지
    public static Message undo() {
        return new Message(Type.UNDO, null, null);
    }
    // REDO 메시지
    public static Message redo() {
        return new Message(Type.REDO, null, null);
    }
    // APPLY 메시지
    public static Message apply(Operation operation) {
        return new Message(Type.APPLY, operation, null);
    }
    
    // JOIN 메시지
    public static Message join(String userName) {
        return new Message(Type.JOIN, userName);
    }
    // LEAVE 메시지
    public static Message leave(String userName) {
        return new Message(Type.LEAVE, userName);
    }
    
    // CURSOR_MOVE 메시지
    public static Message cursorMove(int x, int y) {
        return new Message(Type.CURSOR_MOVE, null, x, y);
    }
    
    // CURSOR_APPLY 메시지
    public static Message cursorApply(String userName, int x, int y) {
        return new Message(Type.CURSOR_APPLY, userName, x, y);
    }
    
    // 닉네임 사용 가능
    public static Message joinAccepted() {
        return new Message(Type.JOIN_ACCEPTED, (String) null);
    }

    // 닉네임 중복
    public static Message joinRejected() {
        return new Message(Type.JOIN_REJECTED, (String) null);
    }
    
    // CHAT 메시지
    public static Message chat(String userName, String chatText, String targetName) {
        return new Message(Type.CHAT, userName, chatText, targetName);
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