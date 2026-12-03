package client.feature.calendar;

import javax.swing.JComponent;

import client.core.HistoryManager;
import client.core.ObjectManager;
import common.CanvasObject;
import common.Feature;
import common.Tool;

/**
 * 캘린더 기능. 버튼을 누르면 창 아래쪽에 새 달력의 달 선택과 지우개 설정 영역이 나타난다.
 * 설정 영역은 하나만 만들어 두므로 다른 도구를 썼다가 돌아와도 고른 값이 유지된다.
 */
public class CalendarFeature implements Feature {

    private final HistoryManager historyManager;
    /** 클릭한 자리에 달력이 있는지 찾고, 수정 직전 최신 달력을 가져올 때 쓴다. */
    private final ObjectManager objectManager;
    private final CalendarOptionsPanel optionsPanel = new CalendarOptionsPanel();
    /** 도구를 새로 만들거나 선택 창을 닫아도 확인 대기 중인 내 수정이 이어지도록 Feature 가 하나를 들고 있다. */
    private final CalendarPending pending;

    public CalendarFeature(HistoryManager historyManager, ObjectManager objectManager) {
        this.historyManager = historyManager;
        this.objectManager = objectManager;
        this.pending = new CalendarPending(historyManager, objectManager);
    }

    @Override
    public String getName() {
        return "캘린더";
    }

    @Override
    public Tool createTool() {
        return new CalendarTool(historyManager, objectManager, optionsPanel, pending);
    }

    @Override
    public JComponent getOptionsPanel() {
        return optionsPanel;
    }

    @Override
    public String getObjectType() {
        return CalendarObject.TYPE;
    }

    @Override
    public CanvasObject decodeObject(String id, String data) {
        CalendarObject calendar = CalendarObject.decode(id, data);
        // 적용되는 모든 달력이 서버 순서대로 여기를 지나므로, 내가 보낸 수정이 되돌아왔는지 알 수 있다.
        pending.onDecoded(id, data);
        return calendar;
    }
}
