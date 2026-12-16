package server.handler;

import common.Message;
import server.ClientConnection;
import server.ServerMessageHandler;
import server.room.Room;
import server.MessageHandlerContext;

/*
 * 클라이언트가 보낸 채팅 메시지를 처리하는 핸들러
 * 전체 채팅과 귓속말을 구분하여 메시지를 전달
 */
public class ChatHandler implements ServerMessageHandler {

    // 이 핸들러가 처리할 메시지 종류를 반환
    @Override
    public Message.Type getType() {
        return Message.Type.CHAT;
    }

    /*
     * 클라이언트가 보낸 채팅 메시지를 처리하는 메서드
     */
    @Override
    public void handle(
            Message message,
            ClientConnection sender,
            Room room,
            MessageHandlerContext context) {

        // 채팅 내용이 없거나 공백뿐이면 처리하지 않음
        if (message.getChatText() == null
                || message.getChatText().isBlank()) {
            return;
        }

        // 귓속말 대상 이름 가져오기
        // null이면 전체 채팅, 이름이 있으면 귓속말
        String targetName = message.getTargetName();

        // 메시지를 보낸 사용자의 이름과 채팅 내용을 포함한 메시지 생성
        // 앞뒤 공백을 제거한 채팅 내용을 사용
        Message chatMessage = Message.chat(
            sender.getUserName(),
            message.getChatText().trim(),
            targetName
        );

        // 전체 채팅
        if (targetName == null) {

            // 현재 방에 참여한 모든 클라이언트에게 메시지 전송
            for (ClientConnection client : room.getClients()) {
                client.send(chatMessage);
            }

            // 전체 채팅 처리가 끝났으므로 메서드 종료
            return;
        }

        // 귓속말 유효성 검사
        // 대상 이름이 공백이거나 자기 자신에게 보내는 경우 처리하지 않음
        if (targetName.isBlank()
                || targetName.equalsIgnoreCase(sender.getUserName())) {
            return;
        }

        // 귓속말을 받을 클라이언트
        ClientConnection target = null;

        // 현재 방에 참여한 클라이언트 중 귓속말 대상 검색
        for (ClientConnection client : room.getClients()) {

            // 대소문자를 구분하지 않고 사용자 이름 비교
            if (client.getUserName().equalsIgnoreCase(targetName)) {
                target = client;
                break;
            }
        }

        // 대상 사용자가 현재 방에 없으면 귓속말을 전송하지 않음
        if (target == null) {
            return;
        }

        // 귓속말을 보낸 사람에게도 메시지를 전송
        sender.send(chatMessage);

        // 귓속말 대상에게 메시지 전송
        target.send(chatMessage);
    }
}