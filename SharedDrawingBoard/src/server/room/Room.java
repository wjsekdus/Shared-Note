package server.room;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import common.Message;
import common.Operation;
import common.RuleConfig;
import common.RuleState;
import server.ClientConnection;
import server.rule.RuleManager;

/*
 * 하나의 공유 낙서방을 관리하는 클래스
 * 방에 참여한 클라이언트, 방장, 그리기 객체, 실행 취소 및 다시 실행 기록,
 * 그리기 규칙 등을 관리
 */
public class Room {

    // 방의 이름
    private final String roomName;

    // 현재 방장으로 지정된 클라이언트
    private ClientConnection owner;
    private common.BoardBackground background = common.BoardBackground.PLAIN;

    public common.BoardBackground getBackground() { return background; }

    public boolean setBackground(ClientConnection sender, common.BoardBackground next) {
        if (sender == null || sender != owner || next == null || next == background) return false;
        background = next;
        return true;
    }

    // 현재 방에 참여한 클라이언트 목록
    private final List<ClientConnection> clients = new ArrayList<>();

    // 현재 방에 존재하는 그리기 객체 목록
    // 객체 ID를 키로 사용하고 해당 객체의 마지막 작업 정보를 값으로 저장
    // LinkedHashMap을 사용하여 객체가 추가된 순서를 유지
    private final Map<String, Operation> currentObjects =
        new LinkedHashMap<>();

    // 실행 취소할 작업을 저장하는 스택
    private final Deque<Message> undoStack = new ArrayDeque<>();

    // 다시 실행할 작업을 저장하는 스택
    private final Deque<Message> redoStack = new ArrayDeque<>();

    // 방에 적용된 그리기 규칙을 관리하는 객체
    private final RuleManager ruleManager;

    /*
     * 생성자
     * roomName: 생성할 방의 이름
     * stateListener: 규칙 상태가 변경되었을 때 변경 내용을 전달받을 함수
     */
    public Room(
            String roomName,
            BiConsumer<Message.Type, RuleState> stateListener) {

        this.roomName = roomName;

        // 현재 Room을 전달하여 방의 규칙을 관리할 객체 생성
        // 규칙 상태가 변경되면 stateListener를 통해 알림
        this.ruleManager = new RuleManager(this, stateListener);
    }

    // 방 이름 반환
    public String getRoomName() {
        return roomName;
    }

    // 현재 방장 반환
    public ClientConnection getOwner() {
        return owner;
    }

    // 현재 참여자 목록 반환
    // 원본 목록을 직접 전달하지 않고 복사본을 반환하여 외부에서 원본 목록이 변경되는 것을 방지
    public List<ClientConnection> getClients() {
        return new ArrayList<>(clients);
    }

    // 현재 방에 존재하는 그리기 객체 목록 반환
    public Map<String, Operation> getCurrentObjects() {
        return currentObjects;
    }

    // 실행 취소 스택 반환
    public Deque<Message> getUndoStack() {
        return undoStack;
    }

    // 다시 실행 스택 반환
    public Deque<Message> getRedoStack() {
        return redoStack;
    }

    // 현재 방에 적용된 규칙 설정 반환
    public RuleConfig getRuleConfig() {
        return ruleManager.getConfig();
    }

    // 현재 방의 규칙 상태 반환
    public RuleState getRuleState() {
        return ruleManager.getState();
    }

    /*
     * 새로운 클라이언트를 방에 추가하는 메서드
     */
    public void addClient(ClientConnection client) {

        // 참여자 목록에 클라이언트 추가
        clients.add(client);

        // 아직 방장이 없다면 새로 입장한 클라이언트를 방장으로 지정
        if (owner == null) {
            owner = client;
        }

        // 새로운 참여자의 입장에 따른 규칙 상태 갱신을 RuleManager에 요청
        ruleManager.onClientJoined(client);
    }

    /*
     * 클라이언트를 방에서 제거하는 메서드
     */
    public void removeClient(ClientConnection client) {

        // 참여자 목록에서 해당 클라이언트 제거
        clients.remove(client);

        // 참여자의 퇴장에 따른 규칙 상태 갱신을 RuleManager에 요청
        ruleManager.onClientLeft(client);

        // 퇴장한 클라이언트가 방장이었다면 방장을 새로 지정
        if (owner == client) {

            // 남아 있는 참여자가 있다면 첫 번째 참여자를 새 방장으로 지정
            // 남아 있는 참여자가 없다면 방장을 null로 설정
            owner = clients.isEmpty() ? null : clients.get(0);
        }
    }

    /*
     * 방장 권한을 다른 클라이언트에게 넘기는 메서드
     * currentOwner: 현재 방장
     * newOwner: 새로 방장이 될 클라이언트
     * 반환값: 권한 이전 성공 여부
     */
    public boolean transferOwner(
            ClientConnection currentOwner,
            ClientConnection newOwner) {

        // 요청자가 현재 방장이 아니거나 새 방장이 방에 참여하고 있지 않으면 실패
        if (owner != currentOwner || !clients.contains(newOwner)) {
            return false;
        }

        // 방장을 새로운 클라이언트로 변경
        owner = newOwner;
        return true;
    }

    /*
     * 방의 그리기 규칙을 변경하는 메서드
     * requester: 규칙 변경을 요청한 클라이언트
     * config: 새로 적용할 규칙 설정
     * 반환값: 규칙 변경 성공 여부
     */
    public boolean setRule(
            ClientConnection requester,
            RuleConfig config) {

        // 요청자가 방장이 아니거나 규칙 설정이 없으면 변경하지 않음
        if (owner != requester || config == null) {
            return false;
        }

        // RuleManager에 새로운 규칙 적용 요청
        ruleManager.changeRule(config);
        return true;
    }

    // 특정 클라이언트가 현재 그리기 권한을 가지고 있는지 확인
    public boolean canDraw(ClientConnection client) {
        return ruleManager.canDraw(client);
    }

    /*
     * 특정 클라이언트의 그리기 권한을 변경하는 메서드
     * requester: 권한 변경을 요청한 클라이언트
     * targetName: 권한을 변경할 대상의 이름
     * allowed: 그리기 허용 여부
     * 반환값: 권한 변경 성공 여부
     */
    public boolean setDrawPermission(
            ClientConnection requester,
            String targetName,
            boolean allowed) {

        // 요청자가 방장이 아니거나 대상 이름이 없으면 변경하지 않음
        if (owner != requester || targetName == null
                || targetName.isBlank()) {
            return false;
        }

        // 실제 권한 변경 작업을 RuleManager에 위임
        return ruleManager.setDrawPermission(targetName, allowed);
    }

    // 방을 종료할 때 RuleManager가 실행 중인 작업이나 타이머를 정리
    public void close() {
        ruleManager.stop();
    }

    // 현재 방에 참여자가 없는지 확인
    public boolean isEmpty() {
        return clients.isEmpty();
    }
}