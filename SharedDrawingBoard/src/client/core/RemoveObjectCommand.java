package client.core;

import common.CanvasObject;
import common.Command;
import common.Operation;

/**
 * 객체 삭제 작업. AddObjectCommand의 반대로, 모든 기능이 공통으로 쓴다.
 * 되돌릴 작업에 객체 데이터를 통째로 담아 두므로 Undo 하면 같은 ID의 객체가 다시 만들어진다.
 */
public class RemoveObjectCommand implements Command {

    private final Operation operation;
    private final Operation undoOperation;

    public RemoveObjectCommand(CanvasObject object) {
        this.operation = Operation.remove(object.getId());
        this.undoOperation = Operation.add(object);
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
