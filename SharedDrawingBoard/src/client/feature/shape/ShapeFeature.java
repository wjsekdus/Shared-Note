package client.feature.shape;

import javax.swing.JComponent;

import client.core.HistoryManager;
import client.core.ObjectManager;
import common.CanvasObject;
import common.Feature;
import common.Tool;

/**
 * 도형 기능. 도형 버튼을 누르면 창 아래쪽에 그리기/지우개 모드, 색상, 굵기 설정 영역이 나타난다.
 * 설정 영역은 하나만 만들어 두므로 다른 도구를 썼다가 돌아와도 고른 값이 유지된다.
 */
public class ShapeFeature implements Feature {

    private final HistoryManager historyManager;
    /** 지우개가 마우스 아래의 객체를 찾을 때 쓴다. */
    private final ObjectManager objectManager;
    private final ShapeOptionsPanel optionsPanel = new ShapeOptionsPanel();

    public ShapeFeature(HistoryManager historyManager, ObjectManager objectManager) {
        this.historyManager = historyManager;
        this.objectManager = objectManager;
    }

    /** 분리 전 방 기록의 stroke 도형을 같은 ID로 복원한다. */
    public static CanvasObject legacy(String id, String data) {
        String[] p = data.split(",");
        int x = Integer.parseInt(p[4]);
        int y = Integer.parseInt(p[5]);
        return new ShapeObject(id, ShapeObject.Kind.valueOf(p[0]), x, y,
                Integer.parseInt(p[6]) - x, Integer.parseInt(p[7]) - y,
                Integer.parseInt(p[2]), new java.awt.Color(Integer.parseInt(p[1]), true),
                client.feature.support.Transform.IDENTITY);
    }

    @Override
    public String getName() {
        return "도형";
    }

    @Override
    public Tool createTool() {
        return new ShapeTool(historyManager, objectManager, optionsPanel);
    }

    @Override
    public JComponent getOptionsPanel() {
        return optionsPanel;
    }

    @Override
    public String getObjectType() {
        return ShapeObject.TYPE;
    }

    @Override
    public CanvasObject decodeObject(String id, String data) {
        return ShapeObject.decode(id, data);
    }
}
