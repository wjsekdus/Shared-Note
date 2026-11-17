package client.core;

import common.CanvasObject;
import common.Command;
import common.Operation;

/**
 * 객체 추가 작업. 모든 기능이 공통으로 쓰는 명령이라 core에 둔다.
 * 추가 작업에 객체 ID가 담겨 있으므로 Undo 후 Redo해도 모든 클라이언트에서 같은 ID로 다시 만들어진다.
 */
public class AddObjectCommand implements Command {

    private final Operation operation;
    private final Operation undoOperation;

    public AddObjectCommand(CanvasObject object) {
        this.operation = Operation.add(object);
        this.undoOperation = Operation.remove(object.getId());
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
