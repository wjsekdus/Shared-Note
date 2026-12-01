package client.feature.text;

import javax.swing.JComponent;

import client.core.HistoryManager;
import client.core.ObjectManager;
import common.CanvasObject;
import common.Feature;
import common.Tool;

/**
 * 텍스트 기능. 버튼을 누르면 창 아래쪽에 글자 색·크기 설정 영역이 나타난다.
 * 설정 영역은 하나만 만들어 두므로 다른 도구를 썼다가 돌아와도 고른 값이 유지된다.
 */
public class TextFeature implements Feature {

    private final HistoryManager historyManager;
    /** 클릭한 자리에 고칠 텍스트가 있는지 찾을 때 쓴다. */
    private final ObjectManager objectManager;
    private final TextOptionsPanel optionsPanel = new TextOptionsPanel();

    public TextFeature(HistoryManager historyManager, ObjectManager objectManager) {
        this.historyManager = historyManager;
        this.objectManager = objectManager;
    }

    @Override
    public String getName() {
        return "텍스트";
    }

    @Override
    public Tool createTool() {
        return new TextTool(historyManager, objectManager, optionsPanel);
    }

    @Override
    public JComponent getOptionsPanel() {
        return optionsPanel;
    }

    @Override
    public String getObjectType() {
        return TextObject.TYPE;
    }

    @Override
    public CanvasObject decodeObject(String id, String data) {
        return TextObject.decode(id, data);
    }
}
