package client.feature.shape;

import common.Command;
import common.Operation;

/**
 * 도형 수정 작업. 같은 ID의 객체를 새 내용으로 바꾸고, 실행 취소하면 수정 전 내용으로 되돌린다.
 */
public class EditShapeCommand implements Command {

    private final Operation operation;
    private final Operation undoOperation;

    public EditShapeCommand(ShapeObject before, ShapeObject after) {
        this.operation = Operation.update(after);
        this.undoOperation = Operation.update(before);
    }

    @Override
    public Operation getOperation() {
        return operation;
    }

    @Override
    public Operation getUndoOperation() {
        return undoOperation;
    }
}
