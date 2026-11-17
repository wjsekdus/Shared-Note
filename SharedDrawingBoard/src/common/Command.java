package common;

/**
 * 실행 취소/다시 실행이 가능한 사용자 작업(객체 추가, 삭제, 이동 등).
 * Command는 직접 객체 목록을 바꾸지 않고 "할 작업"과 "되돌릴 작업"을 Operation으로 만들어 준다.
 * 서버가 이 두 작업을 공용 스택에 쌓아, 누가 했든 가장 최근 작업부터 실행 취소한다.
 */
public interface Command {

    /** 실행할 작업. 다시 실행(Redo) 시에도 서버가 이 작업을 다시 보낸다. */
    Operation getOperation();

    /** getOperation()으로 바뀐 상태를 이전 상태로 되돌리는 작업. */
    Operation getUndoOperation();
}
