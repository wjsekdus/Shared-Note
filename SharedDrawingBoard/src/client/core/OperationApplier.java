package client.core;

import common.CanvasObject;
import common.Feature;
import common.Operation;

/*
  작업(Operation)을 객체 목록에 반영
 */
public class OperationApplier {

    private final ObjectManager objectManager;
    private final FeatureRegistry featureRegistry;

    public OperationApplier(ObjectManager objectManager, FeatureRegistry featureRegistry) {
        this.objectManager = objectManager;
        this.featureRegistry = featureRegistry;
    }

    // APPLY 프로토콜 수신 -> 작업 반영. ObjectManager를 바꾸므로 EDT에서만 호출
    public void apply(Operation operation) {
        switch (operation.getKind()) {
            case ADD -> objectManager.addObject(decode(operation));
            case REMOVE -> objectManager.removeObject(operation.getObjectId());
            case UPDATE -> objectManager.updateObject(decode(operation));
        }
    }

    // 객체 생성 맡김
    private CanvasObject decode(Operation operation) {
        for (Feature feature : featureRegistry.getFeatures()) {
            if (operation.getObjectType().equals(feature.getObjectType())) {
                return feature.decodeObject(operation.getObjectId(), operation.getData());
            }
        }
        throw new IllegalStateException("등록되지 않은 객체 종류입니다: " + operation.getObjectType());
    }
}
