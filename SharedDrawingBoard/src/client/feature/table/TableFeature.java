package client.feature.table;

import javax.swing.JComponent;

import client.core.HistoryManager;
import client.core.ObjectManager;
import common.CanvasObject;
import common.Feature;
import common.Tool;

/**
 * 표 기능. 버튼을 누르면 창 아래쪽에 행·열 수와 행/열 추가·삭제, 지우개 설정 영역이 나타난다.
 * 설정 영역은 하나만 만들어 두므로 다른 도구를 썼다가 돌아와도 고른 값이 유지된다.
 */
public class TableFeature implements Feature {

    private final HistoryManager historyManager;
    /** 클릭한 자리의 표를 찾고, 편집 중인 표의 최신 상태를 읽을 때 쓴다. */
    private final ObjectManager objectManager;
    private final TableOptionsPanel optionsPanel = new TableOptionsPanel();
    /** 표 수정을 순서대로 보낸다. 도구가 다시 만들어지거나 편집 창이 닫혀도 대기 중인 수정이 남도록 여기서 가진다. */
    private final TableEditQueue editQueue;

    public TableFeature(HistoryManager historyManager, ObjectManager objectManager) {
        this.historyManager = historyManager;
        this.objectManager = objectManager;
        this.editQueue = new TableEditQueue(historyManager, objectManager);
    }

    @Override
    public String getName() {
        return "표";
    }

    @Override
    public Tool createTool() {
        return new TableTool(historyManager, objectManager, optionsPanel, editQueue);
    }

    @Override
    public JComponent getOptionsPanel() {
        return optionsPanel;
    }

    @Override
    public String getObjectType() {
        return TableObject.TYPE;
    }

    @Override
    public CanvasObject decodeObject(String id, String data) {
        TableObject table = TableObject.decode(id, data);
        // 적용되는 모든 표가 서버 순서대로 여기를 지나므로, 내가 보낸 수정이 되돌아왔는지 알 수 있다.
        editQueue.onDecoded(id, data);
        return table;
    }
}
