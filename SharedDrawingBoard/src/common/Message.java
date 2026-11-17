package common;

import java.io.ObjectInputFilter;
import java.io.Serializable;

/**
 * 클라이언트와 서버가 TCP로 주고받는 메시지.
 * 클라이언트 -> 서버: CHANGE(새 작업), UNDO, REDO
 * 서버 -> 클라이언트: APPLY(이 작업을 객체 목록에 반영하라)
 */
public final class Message implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 서버 기본 포트 번호. */
    public static final int PORT = 5000;

    /**
     * 역직렬화 허용 목록. 상대가 보낸 바이트로 아무 클래스나 만들어지지 않도록
     * 이 프로젝트의 메시지 클래스만 받아들인다 (ObjectInputStream 보안 대책).
     */
    public static final ObjectInputFilter INPUT_FILTER =
            ObjectInputFilter.Config.createFilter("common.Message;common.Message$Type;"
                    + "common.Operation;common.Operation$Kind;java.lang.Enum;!*");

    public enum Type { CHANGE, UNDO, REDO, APPLY }

    private final Type type;
    /** CHANGE: 실행할 작업, APPLY: 반영할 작업, 그 외 null. */
    private final Operation operation;
    /** CHANGE: 실행 취소할 때 반영할 작업, 그 외 null. */
    private final Operation undoOperation;

    private Message(Type type, Operation operation, Operation undoOperation) {
        this.type = type;
        this.operation = operation;
        this.undoOperation = undoOperation;
    }

    public static Message change(Operation operation, Operation undoOperation) {
        if (operation == null || undoOperation == null) {
            throw new IllegalArgumentException("작업과 실행 취소 작업은 null일 수 없습니다.");
        }
        return new Message(Type.CHANGE, operation, undoOperation);
    }

    public static Message undo() {
        return new Message(Type.UNDO, null, null);
    }

    public static Message redo() {
        return new Message(Type.REDO, null, null);
    }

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
