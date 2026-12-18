package server;

import java.util.function.Consumer;

import common.Message;
import common.Operation;
import server.room.Room;
import server.room.RoomManager;

/**
 * 방 입장과 퇴장에 필요한 규칙 및 참여자 상태 변경을 담당한다.
 */
public class RoomService {

    // 서버에서 생성된 방들을 관리하는 객체
    private final RoomManager roomManager = new RoomManager();

    // 메시지 전파를 담당하는 디스패처
    private final ServerMessageDispatcher messageDispatcher;

    // 서버 로그 출력을 담당하는 함수
    private final Consumer<String> logger;

    /*
     * 생성자
     * messageDispatcher: 클라이언트들에게 메시지를 전파하는 객체
     * logger: 서버 로그를 출력하는 함수
     */
    public RoomService(
            ServerMessageDispatcher messageDispatcher,
            Consumer<String> logger) {

        this.messageDispatcher = messageDispatcher;
        this.logger = logger;
    }

    // 현재 서버에 존재하는 방 이름 목록 반환
    // synchronized: 여러 스레드에서 동시에 방 목록을 조회하거나 변경하는 상황 방지
    public synchronized String[] getRoomNames() {
        return roomManager.getRoomNames();
    }

    /*
     * 클라이언트를 방에 입장시키는 메서드
     *
     * client: 입장할 클라이언트 연결 객체
     * userName: 클라이언트의 사용자 이름
     * roomName: 입장하거나 생성할 방 이름
     * createRoom: true이면 새 방 생성, false이면 기존 방 입장
     *
     * 반환값: 입장 성공 여부
     */
    public synchronized boolean addClient(
            ClientConnection client,
            String userName,
            String roomName,
            boolean createRoom) {

        // 사용자 이름이나 방 이름이 비어 있거나 null인 경우 입장 거부
        if (userName == null || userName.isBlank()
                || roomName == null || roomName.isBlank()) {

            client.send(Message.joinRejected());
            return false;
        }

        // 클라이언트가 입장할 방
        Room room;

        // 새 방을 생성하는 경우
        if (createRoom) {

            // 이미 같은 이름의 방이 존재하면 생성 거부
            if (roomManager.containsRoom(roomName)) {
                client.send(Message.joinRejected());
                return false;
            }

            // 새로운 방 생성
            // 방의 규칙 상태가 변경되면 디스패처를 통해 해당 방의 참여자들에게 전파
            room = roomManager.createRoom(
                roomName,
                (type, state) ->
                    messageDispatcher.broadcastRuleState(
                        roomManager.getRoom(roomName),
                        type,
                        state
                    )
            );

        } else {

            // 기존 방에 입장하는 경우 방 이름으로 방 조회
            room = roomManager.getRoom(roomName);

            // 해당 이름의 방이 존재하지 않으면 입장 거부
            if (room == null) {
                client.send(Message.joinRejected());
                return false;
            }
        }

        // 중복 닉네임 확인
        // 대소문자를 구분하지 않고 같은 이름이 있는지 검사
        for (ClientConnection existing : room.getClients()) {
            if (existing.getUserName().equalsIgnoreCase(userName)) {
                client.send(Message.joinRejected());
                return false;
            }
        }

        // 클라이언트에 사용자 이름과 입장할 방 설정
        client.setUserName(userName);
        client.setRoom(room);

        // 클라이언트에게 방 입장 성공 메시지 전송
        client.send(Message.joinAccepted());

        // 기존 참여자 목록 전달
        // 새로 입장하는 클라이언트가 기존 참여자들을 알 수 있도록 함
        for (ClientConnection existing : room.getClients()) {
            client.send(Message.join(existing.getUserName()));
        }

        // 기존 캔버스 객체 전달
        // 새로 입장한 클라이언트도 현재 방의 그림을 동일하게 볼 수 있도록 함
        for (Operation operation : room.getCurrentObjects().values()) {
            client.send(Message.apply(operation));
        }

        // 새 클라이언트를 방의 참여자 목록에 추가
        room.addClient(client);

        // 현재 방장 정보와 규칙 상태 전달
        client.send(Message.ownerChanged(room.getOwner().getUserName()));
        client.send(Message.backgroundChanged(room.getBackground()));
        client.send(Message.ruleState(room.getRuleState()));

        // 기존 참여자들에게 새로운 참여자가 입장했음을 알림
        for (ClientConnection existing : room.getClients()) {
            existing.send(Message.join(userName));
        }

        // 방 이름, 입장한 사용자 이름, 현재 참여자 수를 서버 로그에 출력
        logger.accept(
            "[" + roomName + "] " + userName
            + " joined. Total: " + room.getClients().size()
        );

        // 입장 성공
        return true;
    }

    /*
     * 클라이언트를 방에서 퇴장시키는 메서드
     * 클라이언트 연결이 종료되었을 때 호출
     */
    public synchronized void removeClient(ClientConnection client) {

        // 클라이언트가 참여 중인 방 조회
        Room room = client.getRoom();

        // 참여 중인 방이 없다면 종료
        if (room == null) {
            return;
        }

        // 퇴장 전 방장 정보 저장
        // 퇴장 후 방장이 변경되었는지 비교하기 위해 사용
        ClientConnection previousOwner = room.getOwner();

        // 방의 참여자 목록에서 해당 클라이언트 제거
        room.removeClient(client);

        // 클라이언트가 더 이상 방에 속하지 않도록 설정
        client.setRoom(null);

        // 남아 있는 참여자들에게 해당 사용자의 퇴장 알림 전송
        for (ClientConnection existing : room.getClients()) {
            existing.send(Message.leave(client.getUserName()));
        }

        // 클라이언트 퇴장으로 방장이 변경되었는지 확인
        // 새로운 방장이 존재하는 경우에만 변경 알림 전송
        if (previousOwner != room.getOwner()
                && room.getOwner() != null) {

            // 변경된 방장의 이름을 담은 메시지 생성
            Message ownerChanged =
                Message.ownerChanged(room.getOwner().getUserName());

            // 남아 있는 모든 참여자에게 새로운 방장 정보 전달
            for (ClientConnection existing : room.getClients()) {
                existing.send(ownerChanged);
            }
        }

        // 방에 남아 있는 참여자가 있다면 현재 규칙 상태를 다시 전파
        // 참여자 변경으로 규칙 상태가 달라졌을 수 있기 때문
        if (!room.isEmpty()) {
            messageDispatcher.broadcastRuleState(
                room,
                Message.Type.RULE_STATE,
                room.getRuleState()
            );
        }

        // 퇴장한 사용자 정보를 서버 로그에 출력
        logger.accept(
            "[" + room.getRoomName() + "] "
            + client.getUserName() + " left."
        );

        // 방에 남은 참여자가 없다면 빈 방 삭제
        if (room.isEmpty()) {
            roomManager.removeRoom(room.getRoomName());

            // 방 삭제 로그 출력
            logger.accept("Room deleted: " + room.getRoomName());
        }
    }

}