
package client;

import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.concurrent.ExecutionException;

import javax.swing.*;
import javax.swing.border.EmptyBorder;

import client.network.ServerConnection;
import common.Message;

/*
 * 닉네임을 입력하고 서버에 접속하는 화면
 * 접속 성공 시 MainFrame을 실행하고,
 * 뒤로가기 시 방 목록 화면으로 돌아간다.
 */
public class ClientLoginFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    private JTextField txtUserName;
    private JButton btnConnect;
    private JButton btnBack;

    // 현재 서버 연결 작업이 진행 중인지 확인
    private boolean connecting = false;

    // 접속 성공 시 실행할 동작을 전달받는 인터페이스
    public interface LoginListener {
        void onConnected(String nickname, ServerConnection connection);
    }

    private final LoginListener listener;

    // 뒤로가기 버튼을 눌렀을 때 실행할 동작
    private final Runnable backAction;

    // 입장할 방 정보
    private final String roomName;
    private final boolean createRoom;

    // 서버 접속 정보
    private final String host;
    private final int port;

    /*
     * 생성자
     * 방 정보, 서버 정보, 접속 성공 동작, 뒤로가기 동작을 전달받는다.
     */
    public ClientLoginFrame(
            String roomName,
            boolean createRoom,
            String host,
            int port,
            LoginListener listener,
            Runnable backAction) {

        this.roomName = roomName;
        this.createRoom = createRoom;
        this.host = host;
        this.port = port;
        this.listener = listener;
        this.backAction = backAction;

        setTitle("공유 낙서장 접속");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setBounds(100, 100, 280, 220);
        setLocationRelativeTo(null);

        // 화면 구성
        JPanel panel = new JPanel(null);
        panel.setBorder(new EmptyBorder(5, 5, 5, 5));
        setContentPane(panel);

        // 입장할 방 이름 표시
        JLabel lblRoom = new JLabel("방 이름: " + roomName);
        lblRoom.setBounds(12, 15, 240, 30);
        panel.add(lblRoom);

        // 닉네임 입력 안내
        JLabel lblUser = new JLabel("User Name");
        lblUser.setBounds(12, 60, 80, 30);
        panel.add(lblUser);

        // 닉네임 입력창
        txtUserName = new JTextField();
        txtUserName.setHorizontalAlignment(SwingConstants.CENTER);
        txtUserName.setBounds(100, 60, 150, 30);
        panel.add(txtUserName);

        // 뒤로가기 버튼
        btnBack = new JButton("뒤로가기");
        btnBack.setBounds(12, 115, 100, 38);
        panel.add(btnBack);

        // 서버 접속 버튼
        btnConnect = new JButton("Connect");
        btnConnect.setBounds(122, 115, 128, 38);
        panel.add(btnConnect);

        // 버튼 이벤트 등록
        btnConnect.addActionListener(e -> connect());
        btnBack.addActionListener(e -> goBack());

        // 닉네임 입력 후 Enter를 눌러도 접속 가능
        txtUserName.addActionListener(e -> connect());

        // 창 우측 상단의 X 버튼도 뒤로가기와 동일하게 처리
        addWindowListener(new WindowAdapter() {

            @Override
            public void windowClosing(WindowEvent e) {
                goBack();
            }
        });
    }

    /*
     * 서버 접속
     * 닉네임을 확인한 후 SwingWorker를 이용해
     * 서버 통신을 별도 스레드에서 처리한다.
     */
    private void connect() {

        String nickname = txtUserName.getText().trim();

        // 닉네임 입력 여부 확인
        if (nickname.isEmpty()) {
            JOptionPane.showMessageDialog(this, "닉네임을 입력하세요.");
            return;
        }

        // 이미 연결 중이라면 중복 실행하지 않음
        if (connecting) {
            return;
        }

        connecting = true;

        // 연결 중에는 버튼 비활성화
        btnConnect.setEnabled(false);
        btnBack.setEnabled(false);
        txtUserName.setEnabled(false);

        btnConnect.setText("Connecting...");

        new SwingWorker<LoginResult, Void>() {

            /*
             * 백그라운드 스레드에서 서버와 통신
             * 방 입장 요청을 보내고 서버의 응답을 받는다.
             */
            @Override
            protected LoginResult doInBackground() throws Exception {

                ServerConnection connection =
                    new ServerConnection(host, port);

                try {
                    // 서버에 방 입장 요청 전송
                    connection.send(
                        Message.join(nickname, roomName, createRoom)
                    );

                    // 서버의 입장 허용 여부 응답 수신
                    Message response = connection.receive();

                    boolean accepted =
                        response.getType() == Message.Type.JOIN_ACCEPTED;

                    // 입장이 거부되면 연결 종료
                    if (!accepted) {
                        connection.close();
                    }

                    return new LoginResult(connection, accepted);

                } catch (Exception e) {

                    // 통신 중 오류가 발생하면 연결 종료
                    connection.close();

                    throw e;
                }
            }

            /*
             * 백그라운드 작업이 끝난 후 실행
             * Swing 컴포넌트 변경은 이곳에서 처리한다.
             */
            @Override
            protected void done() {

                try {
                    LoginResult result = get();

                    // 서버에서 입장을 허용한 경우
                    if (result.accepted) {

                        // 로그인 화면 종료
                        dispose();

                        // 전달받은 접속 성공 동작 실행
                        listener.onConnected(
                            nickname,
                            result.connection
                        );

                    } else {

                        // 입장이 거부된 경우 안내 메시지 표시
                        JOptionPane.showMessageDialog(
                            ClientLoginFrame.this,
                            "방이 없거나 이미 사용 중인 닉네임입니다.",
                            "접속 실패",
                            JOptionPane.WARNING_MESSAGE
                        );

                        // 다시 접속할 수 있도록 상태 복구
                        resetConnectionState();
                    }

                } catch (InterruptedException e) {

                    // 스레드 중단 상태 복구
                    Thread.currentThread().interrupt();

                    showError("연결이 중단되었습니다.");

                } catch (ExecutionException e) {

                    // 서버 연결 중 발생한 오류 표시
                    Throwable cause = e.getCause();

                    showError(
                        cause != null
                            ? cause.getMessage()
                            : "알 수 없는 오류가 발생했습니다."
                    );
                }
            }
        }.execute();
    }

    /*
     * 접속 실패 후 화면 상태 복구
     * 닉네임을 다시 입력하고 접속할 수 있도록 한다.
     */
    private void resetConnectionState() {

        connecting = false;

        btnConnect.setEnabled(true);
        btnBack.setEnabled(true);
        txtUserName.setEnabled(true);

        btnConnect.setText("Connect");
    }

    /*
     * 뒤로가기
     * 연결 중에는 화면이 닫히지 않도록 한다.
     */
    private void goBack() {

        if (connecting) {
            return;
        }

        // 로그인 화면 종료
        dispose();

        // 방 목록 화면으로 돌아가기
        backAction.run();
    }

    /*
     * 서버 연결 오류 발생 시 처리
     * 오류 메시지를 표시하고 버튼 상태를 복구한다.
     */
    private void showError(String message) {

        JOptionPane.showMessageDialog(
            this,
            "서버에 연결하지 못했습니다.\n" + message,
            "연결 실패",
            JOptionPane.ERROR_MESSAGE
        );

        resetConnectionState();
    }

    /*
     * 서버 접속 결과를 저장하는 클래스
     * connection: 서버 연결 객체
     * accepted: 방 입장 허용 여부
     */
    private static class LoginResult {

        ServerConnection connection;
        boolean accepted;

        LoginResult(ServerConnection connection, boolean accepted) {
            this.connection = connection;
            this.accepted = accepted;
        }
    }
}
