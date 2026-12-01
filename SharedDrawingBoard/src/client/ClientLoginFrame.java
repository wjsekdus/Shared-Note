package client;
import java.util.concurrent.ExecutionException;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

import client.network.ServerConnection;
import common.Message;
/**
 * 클라이언트 접속 화면
 * 닉네임, 서버 IP, 포트 번호를 입력받아 서버에 연결한다.
 */
public class ClientLoginFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    private JPanel contentPane;
    private JTextField txtUserName;
    private JTextField txtIpAddress;
    private JTextField txtPortNumber;
    private JButton btnConnect;

    // 서버 연결 성공 후 실행할 동작
    public interface LoginListener {
        void onConnected(String nickname, ServerConnection connection);
    }

    private final LoginListener listener;

    public ClientLoginFrame(LoginListener listener) {
        this.listener = listener;

        setTitle("공유 낙서장 접속");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setBounds(100, 100, 254, 321);
		contentPane = new JPanel();
		contentPane.setBorder(new EmptyBorder(5, 5, 5, 5));
		setContentPane(contentPane);
		contentPane.setLayout(null);
		
		JLabel lblNewLabel = new JLabel("User Name");
		lblNewLabel.setBounds(12, 39, 82, 33);
		contentPane.add(lblNewLabel);
		
		txtUserName = new JTextField();
		txtUserName.setHorizontalAlignment(SwingConstants.CENTER);
		txtUserName.setBounds(101, 39, 116, 33);
		contentPane.add(txtUserName);
		txtUserName.setColumns(10);
		
		JLabel lblIpAddress = new JLabel("IP Address");
		lblIpAddress.setBounds(12, 100, 82, 33);
		contentPane.add(lblIpAddress);
		
		txtIpAddress = new JTextField();
		txtIpAddress.setHorizontalAlignment(SwingConstants.CENTER);
		txtIpAddress.setText("127.0.0.1");
		txtIpAddress.setColumns(10);
		txtIpAddress.setBounds(101, 100, 116, 33);
		contentPane.add(txtIpAddress);
		
		JLabel lblPortNumber = new JLabel("Port Number");
		lblPortNumber.setBounds(12, 163, 82, 33);
		contentPane.add(lblPortNumber);
		
		txtPortNumber = new JTextField();
		txtPortNumber.setText(Message.PORT);
		txtPortNumber.setHorizontalAlignment(SwingConstants.CENTER);
		txtPortNumber.setColumns(10);
		txtPortNumber.setBounds(101, 163, 116, 33);
		contentPane.add(txtPortNumber);
		
		btnConnect = new JButton("Connect");
		btnConnect.setBounds(12, 223, 205, 38);
		contentPane.add(btnConnect);
		
        btnConnect.addActionListener(e -> connect());

        // Enter 키로도 접속 가능
        txtUserName.addActionListener(e -> connect());
        txtIpAddress.addActionListener(e -> connect());
        txtPortNumber.addActionListener(e -> connect());
    }

    // 서버 연결
    private void connect() {
        String nickname = txtUserName.getText().trim();
        String host = txtIpAddress.getText().trim();
        String portText = txtPortNumber.getText().trim();

        // 입력값 검사
        if (nickname.isEmpty() || host.isEmpty() || portText.isEmpty()) {
            JOptionPane.showMessageDialog(
                this, "모든 항목을 입력하세요.",
                "입력 오류", JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        int port;

        try {
            port = Integer.parseInt(portText);

            if (port < 49152 || port > 65535) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(
                this, "포트 번호는 49152~65535 사이의 숫자로 입력해주세요.",
                "입력 오류", JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        btnConnect.setEnabled(false);
        btnConnect.setText("Connecting...");

        // 서버 연결은 별도 스레드에서 실행
        // 서버 연결 및 닉네임 중복 확인
        SwingWorker<LoginResult, Void> worker =
            new SwingWorker<>() {

            @Override
            protected LoginResult doInBackground() throws Exception {
                ServerConnection connection = new ServerConnection(host, port);

                try {
                    // 서버에 닉네임 전송
                    connection.send(Message.join(nickname));

                    // 서버의 응답 대기
                    Message response = connection.receive();

                    // 승인 여부 확인
                    boolean accepted =
                        response.getType() == Message.Type.JOIN_ACCEPTED;

                    if (!accepted) {
                        connection.close();
                    }

                    return new LoginResult(connection, accepted);

                } catch (Exception e) {
                    connection.close();
                    throw e;
                }
            }

            @Override
            protected void done() {
                try {
                    LoginResult result = get();

                    if (result.accepted) {
                        // 닉네임 사용 가능
                        dispose();
                        listener.onConnected(nickname, result.connection);

                    } else {
                        // 닉네임 중복
                        JOptionPane.showMessageDialog(
                            ClientLoginFrame.this,
                            "이미 사용 중인 닉네임입니다.",
                            "접속 실패",
                            JOptionPane.WARNING_MESSAGE
                        );

                        btnConnect.setEnabled(true);
                        btnConnect.setText("Connect");
                    }

                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    showConnectionError("연결이 중단되었습니다.");

                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    showConnectionError(cause.getMessage());
                }
            }
        };

        worker.execute();
    }

    // 연결 실패 시 오류 표시
    private void showConnectionError(String message) {
        JOptionPane.showMessageDialog(
            this,
            "서버에 연결하지 못했습니다.\n" + message,
            "연결 실패",
            JOptionPane.ERROR_MESSAGE
        );

        btnConnect.setEnabled(true);
        btnConnect.setText("Connect");
    }
    
    private static class LoginResult {
        ServerConnection connection;
        boolean accepted;

        LoginResult(ServerConnection connection, boolean accepted) {
            this.connection = connection;
            this.accepted = accepted;
        }
    }
}