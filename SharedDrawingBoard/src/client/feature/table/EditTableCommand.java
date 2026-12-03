package client.feature.table;

import common.Command;
import common.Operation;

/**
 * 표 수정 작업(칸 하나 수정, 행/열 추가·삭제). 같은 ID의 표를 새 내용으로 바꾸고,
 * 실행 취소하면 수정 전 내용으로 되돌린다.
 */
public class EditTableCommand implements Command {

    private final Operation operation;
    private final Operation undoOperation;

    public EditTableCommand(TableObject before, TableObject after) {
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
