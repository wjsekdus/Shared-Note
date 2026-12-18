package server.rule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

import common.Message;
import common.RuleState;
import common.TimedTurnConfig;
import server.ClientConnection;
import server.room.Room;

/*
 * 일정 시간마다 그리기 차례를 다음 사용자에게 넘기는 규칙
 * 순차 또는 랜덤 방식으로 차례를 변경
 */
public class TimedTurnRule implements RoomRule {

    // 규칙이 적용되는 방
    private final Room room;

    // 시간제 턴 규칙의 설정 정보
    private final TimedTurnConfig config;

    // 턴이 변경되었을 때 변경된 상태를 외부에 알리는 함수
    private final BiConsumer<Message.Type, RuleState> stateListener;

    // 턴 순서를 저장하는 사용자 목록
    private final List<ClientConnection> turnOrder = new ArrayList<>();

    // 일정 시간마다 턴 변경 작업을 실행하는 스케줄러
    private ScheduledExecutorService scheduler;

    // 현재 차례인 사용자의 turnOrder 내 인덱스
    private int currentIndex;

    /*
     * 생성자
     * 방에 참여 중인 사용자들을 턴 순서 목록에 추가
     */
    public TimedTurnRule(
            Room room,
            TimedTurnConfig config,
            BiConsumer<Message.Type, RuleState> stateListener) {

        this.room = room;
        this.config = config;
        this.stateListener = stateListener;

        // 현재 방에 참여 중인 사용자들을 턴 순서에 추가
        turnOrder.addAll(room.getClients());

        // 랜덤 방식이면 사용자 순서를 무작위로 섞음
        if (config.getTurnOrder() == TimedTurnConfig.TurnOrder.RANDOM) {
            Collections.shuffle(turnOrder);
        }
    }

    /*
     * 시간제 턴 규칙 시작
     * 설정된 시간마다 다음 사용자에게 차례를 넘기도록 예약
     */
    @Override
    public synchronized void start() {

        // 참여자가 없으면 턴을 진행할 수 없으므로 종료
        if (turnOrder.isEmpty()) {
            return;
        }

        // 턴 변경 작업을 실행할 스케줄러 생성
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {

            // 턴 타이머 전용 스레드 생성
            Thread thread = new Thread(r, "Turn-Timer");

            // 프로그램 종료를 방해하지 않는 데몬 스레드로 설정
            thread.setDaemon(true);

            return thread;
        });

        // 설정된 시간만큼 기다린 뒤 advanceTurn() 실행
        // 이후에도 같은 시간 간격으로 반복 실행
        scheduler.scheduleAtFixedRate(
            this::advanceTurn,
            config.getDuration(),
            config.getDuration(),
            TimeUnit.SECONDS
        );
    }

    /*
     * 다음 사용자에게 턴을 넘기는 메서드
     * 스케줄러에 의해 설정된 시간마다 자동으로 호출
     */
    private void advanceTurn() {

        // 변경된 턴 상태를 저장할 변수
        RuleState state;

        // 턴 목록과 현재 인덱스에 동시에 접근하지 못하도록 동기화
        synchronized (this) {

            // 참여자가 없으면 턴 변경 중단
            if (turnOrder.isEmpty()) {
                return;
            }

            // 랜덤 방식이면 다음 차례를 무작위로 선택
            if (config.getTurnOrder() == TimedTurnConfig.TurnOrder.RANDOM) {
                currentIndex = (int) (Math.random() * turnOrder.size());
            } else {

                // 순차 방식이면 다음 인덱스로 이동
                // 마지막 사용자 다음에는 다시 처음 사용자로 돌아감
                currentIndex = (currentIndex + 1) % turnOrder.size();
            }

            // 변경된 턴 정보를 가져옴
            state = getState();
        }

        // 동기화 영역 밖에서 턴 변경 사실을 외부에 알림
        stateListener.accept(Message.Type.TURN_CHANGED, state);
    }

    /*
     * 시간제 턴 규칙 종료
     */
    @Override
    public synchronized void stop() {

        // 실행 중인 스케줄러가 있다면 종료
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }

        // 턴 순서 목록 초기화
        turnOrder.clear();

        // 현재 턴 인덱스 초기화
        currentIndex = 0;
    }

    /*
     * 특정 사용자가 현재 그리기 차례인지 확인
     */
    @Override
    public synchronized boolean canDraw(ClientConnection client) {

        // 참여자가 없으면 누구도 그릴 수 없음
        if (turnOrder.isEmpty()) {
            return false;
        }

        // 현재 차례인 사용자와 요청한 사용자가 같은 객체인지 확인
        return turnOrder.get(currentIndex) == client;
    }

    /*
     * 새로운 사용자가 방에 참여했을 때 턴 순서에 추가
     */
    @Override
    public synchronized void onClientJoined(ClientConnection client) {

        // 이미 목록에 없는 사용자라면 턴 순서에 추가
        if (!turnOrder.contains(client)) {
            turnOrder.add(client);
        }
    }

    /*
     * 사용자가 방에서 나갔을 때 턴 순서에서 제거
     */
    @Override
    public void onClientLeft(ClientConnection client) {

        // 변경된 턴 상태를 저장할 변수
        RuleState state;

        synchronized (this) {

            // 나간 사용자가 턴 목록에서 몇 번째인지 확인
            int removedIndex = turnOrder.indexOf(client);

            // 목록에 없는 사용자라면 아무 작업도 하지 않음
            if (removedIndex < 0) {
                return;
            }

            // 턴 순서 목록에서 사용자 제거
            turnOrder.remove(removedIndex);

            // 모든 사용자가 나갔다면 인덱스 초기화 후 종료
            if (turnOrder.isEmpty()) {
                currentIndex = 0;
                return;
            }

            // 현재 차례보다 앞에 있던 사용자가 나갔다면
            // 현재 차례의 인덱스가 하나 앞으로 당겨지므로 인덱스 감소
            if (removedIndex < currentIndex) {
                currentIndex--;

            // 현재 차례인 사용자가 나갔고
            // 현재 인덱스가 목록의 마지막 범위를 벗어났다면 처음으로 이동
            } else if (removedIndex == currentIndex
                    && currentIndex >= turnOrder.size()) {
                currentIndex = 0;
            }

            // 사용자 퇴장을 반영한 현재 턴 상태 가져오기
            state = getState();
        }

        // 동기화 영역 밖에서 턴 변경 사실을 외부에 알림
        stateListener.accept(Message.Type.TURN_CHANGED, state);
    }

    /*
     * 현재 시간제 턴 규칙의 상태 반환
     */
    @Override
    public synchronized RuleState getState() {

        // 현재 차례인 사용자의 이름
        String currentUser = null;

        // 턴 순서 목록에 사용자가 존재하면 현재 차례인 사용자 이름 저장
        if (!turnOrder.isEmpty()) {
            currentUser = turnOrder.get(currentIndex).getUserName();
        }

        // 규칙 설정, 현재 차례 사용자, 그리기 허용 사용자 목록을 담아 반환
        // 시간제 턴 규칙에서는 현재 차례인 사용자만 그릴 수 있으므로
        // 별도의 허용 사용자 목록은 전달하지 않음
        return new RuleState(
            config,
            currentUser,
            new String[0]
        );
    }
}