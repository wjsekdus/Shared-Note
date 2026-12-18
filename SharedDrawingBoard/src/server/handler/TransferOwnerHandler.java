package server.handler;

import common.Message;
import server.ClientConnection;
import server.ServerMessageHandler;
import server.room.Room;
import server.MessageHandlerContext;

/*
 * 방장의 권한을 다른 참여자에게 넘기는 핸들러
 */
public class TransferOwnerHandler implements ServerMessageHandler {

    // 이 핸들러가 처리할 메시지 종류를 반환
    @Override
    public Message.Type getType() {
        return Message.Type.TRANSFER_OWNER;
    }

    /*
     * 클라이언트가 요청한 방장 권한 이전을 처리하는 메서드
     */
    @Override
    public void handle(
            Message message,
            ClientConnection sender,
            Room room,
            MessageHandlerContext context) {

        // 요청을 보낸 사용자가 현재 방장이 아니면 처리하지 않음
        if (room.getOwner() != sender) {
            return;
        }

        // 방장 권한을 넘길 대상의 이름 가져오기
        String targetName = message.getTargetName();

        // 대상 이름이 없거나 공백뿐이면 처리하지 않음
        if (targetName == null || targetName.isBlank()) {
            return;
        }

        // 방장 권한을 넘길 클라이언트
        ClientConnection target = null;

        // 현재 방에 참여한 클라이언트 중 대상 사용자 검색
        for (ClientConnection client : room.getClients()) {

            // 대소문자를 구분하지 않고 사용자 이름 비교
            if (client.getUserName().equalsIgnoreCase(targetName)) {
                target = client;
                break;
            }
        }

        // 대상 사용자가 방에 없거나 자기 자신을 대상으로 지정했다면 처리하지 않음
        if (target == null || target == sender) {
            return;
        }

        // 방장 권한 이전 시도
        if (room.transferOwner(sender, target)) {

            // 새로운 방장의 이름을 담은 알림 메시지 생성
            Message ownerChanged =
                Message.ownerChanged(target.getUserName());

            // 방에 참여한 모든 클라이언트에게 방장 변경 사실 전달
            for (ClientConnection client : room.getClients()) {
                client.send(ownerChanged);
            }

            // 방장 권한 이전 내역을 서버 로그에 기록
            context.log(
                "[" + room.getRoomName() + "] "
                + sender.getUserName()
                + " transferred ownership to "
                + target.getUserName()
            );
        }
    }
}