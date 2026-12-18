
package client;

import java.util.concurrent.ExecutionException;

import javax.swing.*;
import javax.swing.border.EmptyBorder;

import client.network.ServerConnection;
import common.Message;

/*
 * 서버에 존재하는 방 목록을 보여주는 화면
 * 방 입장 또는 방 생성을 선택할 수 있다.
 */
public class RoomListFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    // 서버 IP 주소 입력창
    private final JTextField txtIpAddress =
        new JTextField("127.0.0.1");

    // 방 목록 데이터를 저장하는 모델
    private final DefaultListModel<String> roomModel =
        new DefaultListModel<>();

    // 화면에 방 목록을 표시하는 리스트
    private final JList<String> roomList =
        new JList<>(roomModel);

    public RoomListFrame() {

        setTitle("공유 낙서장 - 방 목록");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setBounds(100, 100, 350, 430);
        setLocationRelativeTo(null);

        // 화면 구성
        JPanel panel = new JPanel(null);
        panel.setBorder(new EmptyBorder(5, 5, 5, 5));
        setContentPane(panel);

        // IP 주소 입력 영역
        JLabel lblIp = new JLabel("IP Address");
        lblIp.setBounds(12, 12, 90, 25);
        panel.add(lblIp);

        txtIpAddress.setBounds(105, 12, 215, 25);
        panel.add(txtIpAddress);

        // 방 목록 영역
        JScrollPane scrollPane = new JScrollPane(roomList);
        scrollPane.setBounds(12, 50, 308, 265);
        panel.add(scrollPane);

        // 새로고침 버튼
        JButton btnRefresh = new JButton("새로고침");
        btnRefresh.setBounds(12, 325, 95, 35);
        panel.add(btnRefresh);

        // 방 입장 버튼
        JButton btnEnter = new JButton("방 입장");
        btnEnter.setBounds(117, 325, 95, 35);
        panel.add(btnEnter);

        // 방 생성 버튼
        JButton btnCreate = new JButton("방 생성");
        btnCreate.setBounds(222, 325, 98, 35);
        panel.add(btnCreate);

        // 새로고침 버튼 이벤트
        btnRefresh.addActionListener(e -> refreshRooms());

        // 방 입장 버튼 이벤트
        btnEnter.addActionListener(e -> {

            // 선택한 방 이름 가져오기
            String selected = roomList.getSelectedValue();

            // 방을 선택하지 않은 경우
            if (selected == null) {
                JOptionPane.showMessageDialog(
                    this,
                    "입장할 방을 선택하세요."
                );
                return;
            }

            // 기존 방에 입장하는 로그인 화면 실행
            openLogin(selected, false);
        });

        // 방 생성 버튼 이벤트
        btnCreate.addActionListener(e -> createRoom());

        // 방 목록 선택 상태 변경 이벤트
        roomList.addListSelectionListener(e -> {
            // 필요할 경우 선택 상태에 따른 추가 동작 작성
        });

        // 프로그램 실행 시 방 목록 갱신
        refreshRooms();
    }

    /*
     * 서버에 요청하여 현재 존재하는 방 목록을 가져온다.
     * 서버 통신은 SwingWorker를 이용해 별도 스레드에서 처리한다.
     */
    private void refreshRooms() {

        String host = txtIpAddress.getText().trim();
        int port;

        // 포트 번호 확인
        try {
            port = Integer.parseInt(Message.PORT);

            if (port < 49152 || port > 65535) {
                throw new NumberFormatException();
            }

        } catch (NumberFormatException e) {

            JOptionPane.showMessageDialog(
                this,
                "포트 번호를 확인하세요."
            );
            return;
        }

        // 기존 방 목록 비우기
        roomModel.clear();

        new SwingWorker<String[], Void>() {

            /*
             * 백그라운드 스레드에서 서버에 방 목록 요청
             */
            @Override
            protected String[] doInBackground() throws Exception {

                try (ServerConnection connection =
                    new ServerConnection(host, port)) {

                    return connection.requestRoomList();
                }
            }

            /*
             * 서버 응답을 받은 후 화면에 방 목록 표시
             */
            @Override
            protected void done() {

                try {
                    String[] rooms = get();

                    for (String room : rooms) {
                        roomModel.addElement(room);
                    }

                } catch (InterruptedException e) {

                    Thread.currentThread().interrupt();

                } catch (ExecutionException e) {

                    JOptionPane.showMessageDialog(
                        RoomListFrame.this,
                        "서버에 연결하지 못했습니다.\n"
                            + e.getCause().getMessage()
                    );
                }
            }
        }.execute();
    }

    /*
     * 새로운 방을 생성한다.
     * 방 이름 입력창에서 취소하거나 X를 누르면
     * 아무 작업도 하지 않고 방 목록 화면에 남는다.
     */
    private void createRoom() {

        String roomName = JOptionPane.showInputDialog(
            this,
            "생성할 방 이름을 입력하세요."
        );

        // 취소 버튼 또는 창 닫기, 빈 문자열 입력 처리
        if (roomName == null || roomName.trim().isEmpty()) {
            return;
        }

        // 앞뒤 공백 제거
        roomName = roomName.trim();

        // 이미 존재하는 방인지 확인
        if (roomModel.contains(roomName)) {

            JOptionPane.showMessageDialog(
                this,
                "이미 존재하는 방입니다."
            );
            return;
        }

        // 새 방을 생성하는 로그인 화면 실행
        openLogin(roomName, true);
    }

    /*
     * 닉네임 입력 및 서버 접속 화면을 실행한다.
     *
     * createRoom이 true이면 새 방 생성,
     * false이면 기존 방 입장이다.
     */
    private void openLogin(String roomName, boolean createRoom) {

        String host = txtIpAddress.getText().trim();

        // 포트 번호 확인
        try {
            int port = Integer.parseInt(Message.PORT);

            if (port < 49152 || port > 65535) {
                throw new NumberFormatException();
            }

            // 로그인 화면 생성
            ClientLoginFrame loginFrame =
                new ClientLoginFrame(
                    roomName,
                    createRoom,
                    host,
                    port,

                    // 접속 성공 시 실행할 동작
                    (nickname, connection) -> {

                        // 방 목록 화면 종료
                        dispose();

                        // 메인 화면 실행
                        Main.startClient(nickname, connection);
                    },

                    // 뒤로가기 시 실행할 동작
                    () -> {

                        // 방 목록 화면 다시 표시
                        setVisible(true);

                        // 방 목록 갱신
                        refreshRooms();
                    }
                );

            // 로그인 화면 표시
            loginFrame.setVisible(true);

            // 로그인 화면으로 전환하기 위해 방 목록 숨기기
            setVisible(false);

        } catch (NumberFormatException e) {

            JOptionPane.showMessageDialog(
                this,
                "포트 번호를 확인하세요."
            );
        }
    }
}
