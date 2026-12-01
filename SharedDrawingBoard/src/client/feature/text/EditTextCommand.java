package client.feature.text;

import common.Command;
import common.Operation;

/**
 * 텍스트 수정 작업. 같은 ID의 객체를 새 내용으로 바꾸고, 실행 취소하면 수정 전 내용으로 되돌린다.
 */
public class EditTextCommand implements Command {

    private final Operation operation;
    private final Operation undoOperation;

    public EditTextCommand(TextObject before, TextObject after) {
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
