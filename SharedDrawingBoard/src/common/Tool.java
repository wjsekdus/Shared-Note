package common;

import java.awt.Graphics2D;
import java.awt.event.MouseEvent;

/**
 * 사용자가 선택하는 도구(펜, 표, 캘린더 등)의 공통 인터페이스.
 * CanvasPanel은 마우스 이벤트를 현재 도구에 그대로 전달하고,
 * 실제 동작은 각 Tool 구현 클래스가 결정한다.
 */
public interface Tool {

    void mousePressed(MouseEvent e);

    void mouseDragged(MouseEvent e);

    void mouseReleased(MouseEvent e);

    /**
     * 드래그 중 미리보기처럼 아직 서버에 보내지 않은 임시 모습을 그린다.
     * CanvasPanel이 객체를 모두 그린 뒤 호출한다. 미리보기가 없는 도구는 구현하지 않아도 된다.
     */
    default void drawPreview(Graphics2D g) {
    }
}
