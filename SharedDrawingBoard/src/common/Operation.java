package common;

import java.io.Serializable;

/*
  작업 내용 클래스
 */
public final class Operation implements Serializable {
    private static final long serialVersionUID = 1L;

    public enum Kind {
        ADD,  // 객체 추가
        REMOVE,  // 객체 삭제
        UPDATE  // 객체 수정
    }

    private final Kind kind;
    private final String objectId;
    private final String objectType;
    private final String data;

    private Operation(Kind kind, String objectId, String objectType, String data) {  // 생성자
        if (kind == null || objectId == null) {
            throw new IllegalArgumentException("kind와 objectId는 null일 수 없습니다.");
        }
        this.kind = kind;
        this.objectId = objectId;
        this.objectType = objectType;
        this.data = data;
    }

    // 객체 추가 작업
    public static Operation add(CanvasObject object) {
        if (object.getType() == null || object.encode() == null) {
            throw new IllegalArgumentException("객체 종류와 데이터는 null일 수 없습니다.");
        }
        return new Operation(Kind.ADD, object.getId(), object.getType(), object.encode());
    }

    // 객체 삭제 작업
    public static Operation remove(String objectId) {
        return new Operation(Kind.REMOVE, objectId, null, null);
    }
    
    // 객체 수정 작업
    public static Operation update(CanvasObject object) {
    	if (object.getType() == null || object.encode() == null) {
            throw new IllegalArgumentException("객체 종류와 데이터는 null일 수 없습니다.");
        }
    	return new Operation(Kind.UPDATE, object.getId(), object.getType(), object.encode());
    }
    
    // 현재 객체 상태를 SYNC용 ADD 작업으로 변환
    public Operation toSnapshot() {
        return new Operation(Kind.ADD, objectId, objectType, data);
    }
    
    public Kind getKind() {
        return kind;
    }

    public String getObjectId() {
        return objectId;
    }

    public String getObjectType() {
        return objectType;  // ADD
    }

    public String getData() {
        return data;  // ADD (CanvasObject.encode() 결과)
    }
}