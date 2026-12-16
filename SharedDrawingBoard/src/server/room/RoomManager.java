package server.room;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

import common.Message;
import common.RuleState;

/*
 * 서버에 존재하는 모든 방을 관리하는 클래스
 * 방의 생성, 조회, 삭제 및 방 이름 목록 반환 기능 담당
 */
public class RoomManager {

    // 방 이름을 키로 사용하고 Room 객체를 값으로 저장하는 Map
    // LinkedHashMap을 사용하여 방이 생성된 순서를 유지
    private final Map<String, Room> rooms = new LinkedHashMap<>();

    /*
     * 현재 서버에 존재하는 모든 방의 이름을 반환
     * synchronized: 여러 스레드에서 동시에 방 목록에 접근하는 것을 방지
     */
    public synchronized String[] getRoomNames() {

        // Map의 키(방 이름)들을 배열로 변환하여 반환
        return rooms.keySet().toArray(new String[0]);
    }

    /*
     * 이름으로 방을 검색하여 해당 Room 객체 반환
     */
    public synchronized Room getRoom(String roomName) {
        return rooms.get(roomName);
    }

    /*
     * 해당 이름의 방이 존재하는지 확인
     */
    public synchronized boolean containsRoom(String roomName) {
        return rooms.containsKey(roomName);
    }

    /*
     * 새로운 방을 생성하는 메서드
     * roomName: 생성할 방의 이름
     * stateListener: 방의 규칙 상태가 변경되었을 때 알림을 전달받을 함수
     */
    public synchronized Room createRoom(
            String roomName,
            BiConsumer<Message.Type, RuleState> stateListener) {

        // 이미 같은 이름의 방이 존재하면 생성하지 않고 null 반환
        if (rooms.containsKey(roomName)) {
            return null;
        }

        // 새로운 Room 객체 생성
        Room room = new Room(roomName, stateListener);

        // 생성한 방을 Map에 등록
        rooms.put(roomName, room);

        // 생성한 Room 객체 반환
        return room;
    }

    /*
     * 방 이름을 이용해 방을 삭제하는 메서드
     */
    public synchronized void removeRoom(String roomName) {

        // Map에서 해당 방을 제거하고 제거된 Room 객체 반환
        Room room = rooms.remove(roomName);

        // 실제로 제거된 방이 존재하면 방 종료 처리
        if (room != null) {
            room.close();
        }
    }
}