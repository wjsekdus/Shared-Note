package common;

import java.io.Serializable;

/**
 * 모든 클라이언트의 객체 목록에 똑같이 적용할 변경 하나.
 * 서버는 내용을 해석하지 않고 순서만 정해 그대로 전달하므로, 서버는 기능별 코드를 몰라도 된다.
 */
public final class Operation implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Kind {
        /** 객체 추가. objectId, objectType, data 사용. */
        ADD,
        /** 객체 삭제. objectId만 사용. */
        REMOVE
    }

    private final Kind kind;
    private final String objectId;
    private final String objectType;
    private final String data;

    private Operation(Kind kind, String objectId, String objectType, String data) {
        if (kind == null || objectId == null) {
            throw new IllegalArgumentException("kind와 objectId는 null일 수 없습니다.");
        }
        this.kind = kind;
        this.objectId = objectId;
        this.objectType = objectType;
        this.data = data;
    }

    /** 객체 추가 작업. 객체의 ID·종류·데이터를 담아, 받는 쪽에서 같은 ID의 객체를 다시 만들 수 있게 한다. */
    public static Operation add(CanvasObject object) {
        if (object.getType() == null || object.encode() == null) {
            throw new IllegalArgumentException("객체 종류와 데이터는 null일 수 없습니다.");
        }
        return new Operation(Kind.ADD, object.getId(), object.getType(), object.encode());
    }

    /** 객체 삭제 작업. */
    public static Operation remove(String objectId) {
        return new Operation(Kind.REMOVE, objectId, null, null);
    }

    public Kind getKind() {
        return kind;
    }

    public String getObjectId() {
        return objectId;
    }

    /** ADD일 때만 값이 있다. */
    public String getObjectType() {
        return objectType;
    }

    /** ADD일 때만 값이 있다. CanvasObject.encode() 결과. */
    public String getData() {
        return data;
    }
}
