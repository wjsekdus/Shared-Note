package client.feature.table;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.function.UnaryOperator;

import javax.swing.SwingUtilities;

import client.core.HistoryManager;
import client.core.ObjectManager;

/**
 * 표 수정을 표 ID 마다 하나씩만 서버에 보낸다. 보낸 수정이 APPLY 로 되돌아오기(확인) 전까지
 * 다음 수정은 '변화량'(스냅샷이 아님)으로 줄을 서서 기다린다.
 * 확인이 오면 그 시점의 최신 객체에 다음 변화량을 딱 한 번 적용해 보내므로,
 * 내가 이미 확인받은 수정과 다른 사용자의 수정이 모두 들어 있고 같은 수정이 두 번 적용되지 않는다.
 * 편집 창이 닫혀도 줄은 남아 확인이 올 때마다 계속 보낸다(TableFeature 가 하나만 가진다).
 */
class TableEditQueue {

    /** 표 하나의 대기 상태. */
    private static class State {
        /** 보냈지만 아직 확인받지 못한 수정의 encode() 문자열. 확인을 기다리는 중이 아니면 null. */
        String inFlightData;
        /** inFlightData 를 만든 변화량. 확인 전까지 낙관적 상태에 얹는다. */
        UnaryOperator<TableObject> inFlightDelta;
        /** 확인을 받은 뒤 다음 수정을 보내기 전까지(최신 객체가 반영되기를 기다리는 동안) true. */
        boolean busy;
        final Queue<UnaryOperator<TableObject>> deltas = new ArrayDeque<>();
    }

    private final HistoryManager historyManager;
    private final ObjectManager objectManager;
    private final Map<String, State> states = new HashMap<>();

    TableEditQueue(HistoryManager historyManager, ObjectManager objectManager) {
        this.historyManager = historyManager;
        this.objectManager = objectManager;
    }

    /** 수정 하나를 줄에 넣는다. 보내는 중인 수정이 없으면 바로 보낸다. */
    void submit(String id, UnaryOperator<TableObject> delta) {
        State state = states.computeIfAbsent(id, k -> new State());
        state.deltas.add(delta);
        if (!state.busy) {
            sendNext(id, state);
        }
    }

    /**
     * 서버에서 받은 표(id, data)를 알린다(APPLY 순서대로). 우리가 보낸 것과 똑같은 data 이면 확인된 것이다.
     * 이 호출은 ObjectManager 에 반영되기 전이므로, 다음 수정은 반영된 뒤(이벤트 큐 다음 차례)에 보낸다.
     */
    void onDecoded(String id, String data) {
        State state = states.get(id);
        if (state == null || !data.equals(state.inFlightData)) {
            return;
        }
        state.inFlightData = null;
        // 확인된 수정은 이 APPLY 가 곧 ObjectManager 에 반영하므로 낙관적 상태에서는 더 얹지 않는다.
        state.inFlightDelta = null;
        SwingUtilities.invokeLater(() -> {
            // 그 사이 버려지고 새로 만들어진 줄(같은 ID)을 건드리지 않도록 내가 잡은 상태일 때만 동작한다.
            if (states.get(id) == state) {
                state.busy = false;
                sendNext(id, state);
            }
        });
    }

    /** 표가 사라졌을 때 그 표의 대기 상태를 버린다. */
    void discard(String id) {
        states.remove(id);
    }

    /**
     * 사용자가 보게 될 표: 최신 객체에 보낸 뒤 확인 전인 수정과 줄에 선 수정을 차례로 얹는다.
     * ObjectManager 는 건드리지 않는다.
     */
    TableObject optimistic(String id, TableObject managed) {
        State state = states.get(id);
        if (state == null) {
            return managed;
        }
        TableObject result = managed;
        if (state.inFlightDelta != null) {
            result = state.inFlightDelta.apply(result);
        }
        for (UnaryOperator<TableObject> delta : state.deltas) {
            result = delta.apply(result);
        }
        return result;
    }

    /** 줄의 맨 앞 변화량을 최신 객체에 적용해 보낸다. 달라지는 게 없거나 적용할 수 없는 것은 건너뛴다. */
    private void sendNext(String id, State state) {
        if (states.get(id) != state) {
            return;
        }
        while (!state.deltas.isEmpty()) {
            if (!(objectManager.getObjectById(id) instanceof TableObject latest)) {
                states.remove(id, state);
                return;
            }
            UnaryOperator<TableObject> delta = state.deltas.poll();
            TableObject next = delta.apply(latest);
            if (next.encode().equals(latest.encode())) {
                continue;
            }
            state.busy = true;
            state.inFlightData = next.encode();
            state.inFlightDelta = delta;
            historyManager.executeCommand(new EditTableCommand(latest, next));
            return;
        }
        state.busy = false;
        states.remove(id, state);
    }
}
