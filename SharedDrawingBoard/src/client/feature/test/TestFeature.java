package client.feature.test;

import client.core.HistoryManager;
import common.CanvasObject;
import common.Feature;
import common.Tool;

/**
 * 테스트 기능. 도구가 객체를 추가하려면 관리자 객체가 필요하므로 생성자로 받아 두었다가 도구에 넘긴다.
 */
public class TestFeature implements Feature {

    private final HistoryManager historyManager;

    public TestFeature(HistoryManager historyManager) {
        this.historyManager = historyManager;
    }

    @Override
    public String getObjectType() {
        return TestObject.TYPE;
    }

    @Override
    public CanvasObject decodeObject(String id, String data) {
        return TestObject.decode(id, data);
    }

    @Override
    public String getName() {
        return "테스트 사각형";
    }

    @Override
    public Tool createTool() {
        return new TestTool(historyManager);
    }
}
