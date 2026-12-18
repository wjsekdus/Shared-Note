package client.feature.drawing;

import javax.swing.JComponent;

import client.core.HistoryManager;
import client.core.ObjectManager;
import common.CanvasObject;
import common.Feature;
import common.Tool;

/**
 * 펜 기능. 펜 버튼을 누르면 창 아래쪽에 그리기/지우개 모드, 색상, 굵기 설정 영역이 나타난다.
 * 설정 영역은 하나만 만들어 두므로 다른 도구를 썼다가 돌아와도 고른 값이 유지된다.
 */
public class PenFeature implements Feature {

    private final HistoryManager historyManager;
    /** 지우개가 마우스 아래의 객체를 찾을 때 쓴다. */
    private final ObjectManager objectManager;
    private final PenOptionsPanel optionsPanel = new PenOptionsPanel();

    public PenFeature(HistoryManager historyManager, ObjectManager objectManager) {
        this.historyManager = historyManager;
        this.objectManager = objectManager;
    }

    @Override
    public String getName() {
        return "펜";
    }

    @Override
    public Tool createTool() {
        return new PenTool(historyManager, objectManager, optionsPanel);
    }

    @Override
    public JComponent getOptionsPanel() {
        return optionsPanel;
    }

    @Override
    public String getObjectType() {
        return StrokeObject.TYPE;
    }

    @Override
    public CanvasObject decodeObject(String id, String data) {
        return switch (data.split(",", 2)[0]) {
            case "LINE", "RECT", "OVAL", "TRIANGLE" -> client.feature.shape.ShapeFeature.legacy(id, data);
            default -> StrokeObject.decode(id, data);
        };
    }
}
