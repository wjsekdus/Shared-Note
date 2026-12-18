package server;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

import common.Message;
import server.room.Room;

/*
 * 클라이언트별 연결 관리 및 메시지 송수신 담당
 * 각 클라이언트와 서버 사이의 통신을 처리
 */
public class ClientConnection implements Runnable {

    // 해당 클라이언트와 연결된 소켓
    private final Socket socket;

    // 클라이언트의 요청을 처리하고 방을 관리하는 서버 컨트롤러
    private final ServerController controller;

    // 클라이언트에게 메시지를 보내기 위한 출력 스트림
    private ObjectOutputStream out;

    // 클라이언트로부터 메시지를 받기 위한 입력 스트림
    private ObjectInputStream in;

    // 현재 연결된 클라이언트의 사용자 이름
    private String userName;

    // 현재 클라이언트가 참여하고 있는 방
    private Room room;

    /*
     * 생성자
     * socket: 클라이언트와 연결된 소켓
     * controller: 서버의 요청 처리 및 방 관리 담당 객체
     */
    ClientConnection(Socket socket, ServerController controller) {
        this.socket = socket;
        this.controller = controller;
    }

    // 현재 클라이언트의 사용자 이름 반환
    public String getUserName() {
        return userName;
    }

    // 현재 클라이언트의 사용자 이름 설정
    void setUserName(String userName) {
        this.userName = userName;
    }

    // 현재 클라이언트가 참여 중인 방 반환
    public Room getRoom() {
        return room;
    }

    // 현재 클라이언트가 참여할 방 설정
    void setRoom(Room room) {
        this.room = room;
    }

    /*
     * 클라이언트와의 통신을 담당하는 실행 메서드
     * 별도 스레드에서 실행되어 클라이언트의 메시지를 계속 수신
     */
    @Override
    public void run() {
        try {
            // 클라이언트에게 메시지를 보내기 위한 출력 스트림 생성
            out = new ObjectOutputStream(socket.getOutputStream());

            // 직렬화 스트림의 헤더를 먼저 전송
            out.flush();

            // 클라이언트로부터 메시지를 받기 위한 입력 스트림 생성
            in = new ObjectInputStream(socket.getInputStream());

            // 역직렬화 과정에서 허용할 객체 종류를 제한하여 보안 강화
            in.setObjectInputFilter(Message.INPUT_FILTER);

            // 클라이언트가 처음 보낸 메시지 수신
            Message firstMessage = (Message) in.readObject();

            // 방 목록 요청인 경우
            if (firstMessage.getType() == Message.Type.ROOM_LIST_REQUEST) {

                // 현재 서버에 존재하는 방 목록을 클라이언트에게 전송
                send(Message.roomList(controller.getRoomNames()));

                // 방 목록 전송 후 현재 연결 처리 종료
                return;
            }

            // 방 입장 요청이 아니거나 사용자 이름 또는 방 이름이 없는 경우
            if (firstMessage.getType() != Message.Type.JOIN
                    || firstMessage.getUserName() == null
                    || firstMessage.getRoomName() == null) {

                // 올바르지 않은 요청이므로 연결 처리 종료
                return;
            }

            // 입장 요청에서 사용자 이름 저장
            userName = firstMessage.getUserName();

            // 서버 컨트롤러에 클라이언트 추가 및 방 입장 요청
            // 방 생성 여부에 따라 새 방을 만들거나 기존 방에 입장
            boolean accepted = controller.addClient(
                this,
                userName,
                firstMessage.getRoomName(),
                firstMessage.isCreateRoom()
            );

            // 방 입장이 거부되었다면 연결 처리 종료
            if (!accepted) {
                return;
            }

            // 연결이 유지되는 동안 클라이언트의 메시지를 계속 수신
            while (true) {

                // 클라이언트가 보낸 메시지를 수신
                Message message = (Message) in.readObject();

                // 수신한 메시지를 서버 컨트롤러에 전달하여 처리
                controller.handle(message, this);
            }

        } catch (IOException | ClassNotFoundException
                | ClassCastException e) {

            // 통신 오류, 역직렬화 오류 등이 발생하면 연결 종료 로그 출력
            System.out.println(
                "연결 종료: " + socket.getRemoteSocketAddress()
            );

        } finally {

            // 연결 종료 시 서버 컨트롤러에서 해당 클라이언트 제거
            controller.removeClient(this);

            // 소켓 닫기
            close();
        }
    }

    /*
     * 클라이언트에게 메시지를 전송하는 메서드
     * synchronized: 여러 스레드에서 동시에 메시지를 보내는 상황 방지
     */
    public synchronized void send(Message message) {

        // 출력 스트림이 아직 생성되지 않았거나 소켓이 닫혀 있으면 전송하지 않음
        if (out == null || socket.isClosed()) {
            return;
        }

        try {
            // 메시지 객체를 직렬화하여 클라이언트에게 전송
            out.writeObject(message);

            // 이전에 전송한 객체의 참조 정보를 초기화
            // 같은 객체가 다시 전송되더라도 최신 상태가 전달되도록 함
            out.reset();

            // 버퍼에 남아 있는 데이터를 실제로 전송
            out.flush();

        } catch (IOException e) {

            // 메시지 전송 중 오류가 발생하면 연결 종료
            close();
        }
    }

    // 클라이언트와의 소켓 연결을 종료하는 메서드
    private void close() {
        try {
            socket.close();

        } catch (IOException e) {
            // 이미 종료되었거나 닫는 과정에서 오류가 발생한 경우 별도 처리하지 않음
        }
    }
}