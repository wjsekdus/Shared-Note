package client;

import java.util.concurrent.ExecutionException;

import javax.swing.*;
import javax.swing.border.EmptyBorder;

import client.network.ServerConnection;
import common.Message;

public class ClientLoginFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    private JTextField txtUserName;
    private JButton btnConnect;

    public interface LoginListener {
        void onConnected(String nickname, ServerConnection connection);
    }

    private final LoginListener listener;

    private final String roomName;
    private final boolean createRoom;
    private final String host;
    private final int port;

    public ClientLoginFrame(
        String roomName,
        boolean createRoom,
        String host,
        int port,
        LoginListener listener
    ) {
        this.roomName = roomName;
        this.createRoom = createRoom;
        this.host = host;
        this.port = port;
        this.listener = listener;

        setTitle("공유 낙서장 접속");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setBounds(100, 100, 280, 220);
        setLocationRelativeTo(null);

        JPanel panel = new JPanel(null);
        panel.setBorder(new EmptyBorder(5, 5, 5, 5));
        setContentPane(panel);

        JLabel lblRoom = new JLabel("방 이름: " + roomName);
        lblRoom.setBounds(12, 15, 240, 30);
        panel.add(lblRoom);

        JLabel lblUser = new JLabel("User Name");
        lblUser.setBounds(12, 60, 80, 30);
        panel.add(lblUser);

        txtUserName = new JTextField();
        txtUserName.setHorizontalAlignment(SwingConstants.CENTER);
        txtUserName.setBounds(100, 60, 150, 30);
        panel.add(txtUserName);

        btnConnect = new JButton("Connect");
        btnConnect.setBounds(12, 115, 238, 38);
        panel.add(btnConnect);

        btnConnect.addActionListener(e -> connect());
        txtUserName.addActionListener(e -> connect());
    }

    private void connect() {
        String nickname = txtUserName.getText().trim();

        if (nickname.isEmpty()) {
            JOptionPane.showMessageDialog(this, "닉네임을 입력하세요.");
            return;
        }

        btnConnect.setEnabled(false);
        btnConnect.setText("Connecting...");

        new SwingWorker<LoginResult, Void>() {

            @Override
            protected LoginResult doInBackground() throws Exception {
                ServerConnection connection =
                    new ServerConnection(host, port);

                try {
                    connection.send(
                        Message.join(nickname, roomName, createRoom)
                    );

                    Message response = connection.receive();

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
                        dispose();
                        listener.onConnected(nickname, result.connection);

                    } else {
                        JOptionPane.showMessageDialog(
                            ClientLoginFrame.this,
                            "방이 없거나 이미 사용 중인 닉네임입니다.",
                            "접속 실패",
                            JOptionPane.WARNING_MESSAGE
                        );

                        btnConnect.setEnabled(true);
                        btnConnect.setText("Connect");
                    }

                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    showError("연결이 중단되었습니다.");

                } catch (ExecutionException e) {
                    showError(e.getCause().getMessage());
                }
            }
        }.execute();
    }

    private void showError(String message) {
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
