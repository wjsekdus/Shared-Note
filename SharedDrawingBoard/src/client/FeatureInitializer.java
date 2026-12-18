package client;

import client.core.FeatureRegistry;
import client.core.HistoryManager;
import client.core.ObjectManager;
import client.feature.calendar.CalendarFeature;
import client.feature.drawing.PenFeature;
import client.feature.table.TableFeature;
import client.feature.test.TestFeature;
import client.feature.shape.ShapeFeature;
import client.feature.text.TextFeature;

/*
 * 클라이언트에서 사용할 기능들을 초기화하고 FeatureRegistry에 등록한다.
 * 각 기능에 필요한 관리자 객체를 생성자에 전달하여 기능 간 의존성을 설정한다.
 */
public class FeatureInitializer {

    /*
     * 기능 객체들을 생성하고 FeatureRegistry에 등록한다.
     *
     * @param historyManager 작업 내역을 관리하는 객체
     * @param objectManager  캔버스 객체를 관리하는 객체
     * @return 등록된 기능들을 관리하는 FeatureRegistry
     */
    public static FeatureRegistry initialize(
            HistoryManager historyManager,
            ObjectManager objectManager) {

        // 기능들을 등록할 레지스트리 생성
        FeatureRegistry registry = new FeatureRegistry();

        // 테스트 기능 등록
        registry.register(new TestFeature(historyManager));

        // 펜 그리기 기능 등록
        registry.register(new PenFeature(historyManager, objectManager));
        registry.register(new ShapeFeature(historyManager, objectManager));

        // 텍스트 입력 기능 등록
        registry.register(new TextFeature(historyManager, objectManager));

        // 표 생성 및 관리 기능 등록
        registry.register(new TableFeature(historyManager, objectManager));

        // 달력 생성 및 관리 기능 등록
        registry.register(new CalendarFeature(historyManager, objectManager));

        // 초기화가 완료된 기능 레지스트리 반환
        return registry;
    }
}
