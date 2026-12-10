package client.feature.calendar;

import common.Command;
import common.Operation;

/**
 * 캘린더 수정 작업(일정 한 칸 또는 표시하는 달). 같은 ID의 객체를 새 내용으로 바꾸고,
 * 실행 취소하면 수정 전 내용으로 되돌린다.
 */
public class EditCalendarCommand implements Command {

    private final Operation operation;
    private final Operation undoOperation;

    public EditCalendarCommand(CalendarObject before, CalendarObject after) {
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
