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
    public static final String PORT = "5000";  // 서버 기본 포트 번호
    // 역직렬화 허용 목록. 상대가 보낸 바이트로 아무 클래스나 만들어지지 않도록. 
    // ObjectInputStream 보안 대책.(client.network.serverConnection)
    public static final ObjectInputFilter INPUT_FILTER =
            ObjectInputFilter.Config.createFilter("common.Message;common.Message$Type;"
                    + "common.Operation;common.Operation$Kind;java.lang.Enum;!*");

    public enum Type { CHANGE, UNDO, REDO, APPLY }  // 프로토콜 종류

    private final Type type;
    private final Operation operation;  //CHANGE: 실행할 작업, APPLY: 반영할 작업
    private final Operation undoOperation;  // CHANGE: 실행 취소할 때 반영할 작업

    private Message(Type type, Operation operation, Operation undoOperation) {
        this.type = type;
        this.operation = operation;
        this.undoOperation = undoOperation;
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

    public Type getType() {
        return type;
    }

    public Operation getOperation() {
        return operation;
    }

    public Operation getUndoOperation() {
        return undoOperation;
    }
}