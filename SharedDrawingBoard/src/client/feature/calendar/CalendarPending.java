package client.feature.calendar;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.function.UnaryOperator;

import javax.swing.SwingUtilities;

import client.core.HistoryManager;
import client.core.ObjectManager;

/**
 * 달력 수정을 달력 ID 마다 하나씩만 서버에 보낸다. 보낸 수정이 APPLY 로 되돌아오기(확인) 전까지
 * 다음 수정(날짜별 일정, 달)은 '변화량'(스냅샷이 아님)으로 줄을 서서 기다린다.
 * 확인이 오면 그 시점의 최신 객체에 다음 변화량을 딱 한 번 적용해 보내므로,
 * 내가 이미 확인받은 수정과 다른 사용자의 수정이 모두 들어 있고 같은 수정이 두 번 적용되지 않는다.
 * 시간이 지났다고 버리거나 값이 같은지로 확인을 추측하지 않는다. 확인은 보낸 encode() 문자열과 정확히 같은 data 가 올 때만 인정한다.
 * 선택 창이 닫혀도 줄은 남아 확인이 올 때마다 계속 보낸다(CalendarFeature 가 하나만 가진다).
 */
class CalendarPending {

    /** 달력 하나의 대기 상태. */
    private static class State {
        /** 보냈지만 아직 확인받지 못한 수정의 encode() 문자열. 확인을 기다리는 중이 아니면 null. */
        String inFlightData;
        /** 보낸 수정의 변화량. 다음 수정을 보낼 때까지 화면 표시용으로 남겨 둔다. */
        UnaryOperator<CalendarObject> inFlight;
        /** 보낸 뒤 다음 수정을 보내기 전까지(확인 대기 + 최신 객체가 반영되기를 기다리는 동안) true. */
        boolean busy;
        final Queue<UnaryOperator<CalendarObject>> deltas = new ArrayDeque<>();
    }

    private final HistoryManager historyManager;
    private final ObjectManager objectManager;
    private final Map<String, State> states = new HashMap<>();

    CalendarPending(HistoryManager historyManager, ObjectManager objectManager) {
        this.historyManager = historyManager;
        this.objectManager = objectManager;
    }

    /** 최신 객체에 아직 확인 안 된 내 수정(보낸 것 + 줄 선 것)을 겹친 달력. 화면 표시와 새 수정의 기준으로 쓴다. */
    CalendarObject effective(CalendarObject latest) {
        State state = states.get(latest.getId());
        if (state == null) {
            return latest;
        }
        CalendarObject result = latest;
        if (state.inFlight != null) {
            result = state.inFlight.apply(result);
        }
        for (UnaryOperator<CalendarObject> delta : state.deltas) {
            result = delta.apply(result);
        }
        return result;
    }

    /** 날짜 하나의 일정 수정을 줄에 넣는다. */
    void submitEntry(String id, LocalDate date, String text) {
        submit(id, calendar -> calendar.withEntry(date, text));
    }

    /** 표시하는 달 수정을 줄에 넣는다. */
    void submitMonth(String id, YearMonth month) {
        submit(id, calendar -> calendar.withMonth(month));
    }

    /** 칸 크기 수정(크기 조절)을 줄에 넣는다. */
    void submitCellSize(String id, int cellW, int cellH) {
        submit(id, calendar -> calendar.withCellSize(cellW, cellH));
    }

    private void submit(String id, UnaryOperator<CalendarObject> delta) {
        State state = states.computeIfAbsent(id, k -> new State());
        state.deltas.add(delta);
        if (!state.busy) {
            sendNext(id, state);
        }
    }

    /**
     * 서버에서 받은 달력(id, data)을 알린다(APPLY 순서대로). 우리가 보낸 것과 똑같은 data 이면 확인된 것이다.
     * 이 호출은 ObjectManager 에 반영되기 전이므로, 다음 수정은 반영된 뒤(이벤트 큐 다음 차례)에 보낸다.
     */
    void onDecoded(String id, String data) {
        State state = states.get(id);
        if (state == null || !data.equals(state.inFlightData)) {
            return;
        }
        state.inFlightData = null;
        // 확인된 수정은 곧 ObjectManager 에 반영되므로 겹쳐 보이지 않게 바로 뺀다. busy 는 다음 전송 전까지 순서 보장용으로 둔다.
        state.inFlight = null;
        SwingUtilities.invokeLater(() -> {
            // 그 사이 discard 되었거나 새 상태로 바뀌었으면 이 예약은 무효다.
            if (states.get(id) != state) {
                return;
            }
            state.busy = false;
            sendNext(id, state);
        });
    }

    /** 달력이 사라졌을 때 그 달력의 대기 상태를 버린다. */
    void discard(String id) {
        states.remove(id);
    }

    /** 줄의 맨 앞 변화량을 최신 객체에 적용해 보낸다. 달라지는 게 없는 것은 건너뛰고, 달력이 없으면 줄을 비운다. */
    private void sendNext(String id, State state) {
        state.inFlight = null;
        while (!state.deltas.isEmpty()) {
            if (!(objectManager.getObjectById(id) instanceof CalendarObject latest)) {
                states.remove(id);
                return;
            }
            UnaryOperator<CalendarObject> delta = state.deltas.poll();
            CalendarObject next = delta.apply(latest);
            if (next.encode().equals(latest.encode())) {
                continue;
            }
            state.busy = true;
            state.inFlight = delta;
            state.inFlightData = next.encode();
            historyManager.executeCommand(new EditCalendarCommand(latest, next));
            return;
        }
        state.busy = false;
        states.remove(id);
    }
}