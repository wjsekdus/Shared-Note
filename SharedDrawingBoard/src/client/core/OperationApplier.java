package client.core;

import common.CanvasObject;
import common.Feature;
import common.Operation;

/**
 * 서버가 보낸 작업(Operation)을 객체 목록에 반영한다.
 * 모든 클라이언트가 서버가 정한 같은 순서로 이 메서드를 거치므로 화면 상태가 서로 같아진다.
 */
public class OperationApplier {

    private final ObjectManager objectManager;
    private final FeatureRegistry featureRegistry;

    public OperationApplier(ObjectManager objectManager, FeatureRegistry featureRegistry) {
        this.objectManager = objectManager;
        this.featureRegistry = featureRegistry;
    }

    /** 작업을 반영한다. ObjectManager를 바꾸므로 EDT에서만 호출한다. */
    public void apply(Operation operation) {
        switch (operation.getKind()) {
            case ADD -> objectManager.addObject(decode(operation));
            case REMOVE -> objectManager.removeObject(operation.getObjectId());
        }
    }

    /** 객체 종류에 맞는 기능에게 객체 생성을 맡겨, 이 클래스가 기능별 코드를 몰라도 되게 한다. */
    private CanvasObject decode(Operation operation) {
        for (Feature feature : featureRegistry.getFeatures()) {
            if (operation.getObjectType().equals(feature.getObjectType())) {
                return feature.decodeObject(operation.getObjectId(), operation.getData());
            }
        }
        throw new IllegalStateException("등록되지 않은 객체 종류입니다: " + operation.getObjectType());
    }
}
