package client.feature.drawing;

/**
 * 펜 설정 영역에서 고르는 모드. 지우개를 뺀 모드는 StrokeObject 에 저장되어 그리는 방식을 정한다.
 */
public enum PenMode {
    DRAW("그리기"),
    HIGHLIGHTER("형광펜"),
    SPRAY("분무기"),
    ERASER("지우개");

    /** 모드 버튼에 보이는 이름. */
    final String label;

    PenMode(String label) {
        this.label = label;
    }

}
