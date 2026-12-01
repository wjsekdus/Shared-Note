
package client;

import java.util.concurrent.ExecutionException;

import javax.swing.*;
import javax.swing.border.EmptyBorder;

import client.network.ServerConnection;
import common.Message;

public class RoomListFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    private final JTextField txtIpAddress = new JTextField("127.0.0.1");
    private final JTextField txtPortNumber = new JTextField(Message.PORT);

    private final DefaultListModel<String> roomModel =
        new DefaultListModel<>();

    private final JList<String> roomList = new JList<>(roomModel);

    public RoomListFrame() {
        setTitle("공유 낙서장 - 방 목록");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setBounds(100, 100, 350, 430);
        setLocationRelativeTo(null);

        JPanel panel = new JPanel(null);
        panel.setBorder(new EmptyBorder(5, 5, 5, 5));
        setContentPane(panel);

        JLabel lblIp = new JLabel("IP Address");
        lblIp.setBounds(12, 12, 90, 25);
        panel.add(lblIp);

        txtIpAddress.setBounds(105, 12, 215, 25);
        panel.add(txtIpAddress);

        JLabel lblPort = new JLabel("Port Number");
        lblPort.setBounds(12, 47, 90, 25);
        panel.add(lblPort);

        txtPortNumber.setBounds(105, 47, 215, 25);
        panel.add(txtPortNumber);

        JScrollPane scrollPane = new JScrollPane(roomList);
        scrollPane.setBounds(12, 85, 308, 230);
        panel.add(scrollPane);

        JButton btnRefresh = new JButton("새로고침");
        btnRefresh.setBounds(12, 325, 95, 35);
        panel.add(btnRefresh);

        JButton btnEnter = new JButton("방 입장");
        btnEnter.setBounds(117, 325, 95, 35);
        panel.add(btnEnter);

        JButton btnCreate = new JButton("방 생성");
        btnCreate.setBounds(222, 325, 98, 35);
        panel.add(btnCreate);

        btnRefresh.addActionListener(e -> refreshRooms());

        btnEnter.addActionListener(e -> {
            String selected = roomList.getSelectedValue();

            if (selected == null) {
                JOptionPane.showMessageDialog(this, "입장할 방을 선택하세요.");
                return;
            }

            openLogin(selected, false);
        });

        btnCreate.addActionListener(e -> createRoom());

        roomList.addListSelectionListener(e -> {
            // 목록 선택 상태 반영
        });

        refreshRooms();
    }

    private void refreshRooms() {
        String host = txtIpAddress.getText().trim();
        int port;

        try {
            port = Integer.parseInt(txtPortNumber.getText().trim());

            if (port < 49152 || port > 65535) {
                throw new NumberFormatException();
            }

        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "포트 번호를 확인하세요.");
            return;
        }

        roomModel.clear();

        new SwingWorker<String[], Void>() {

            @Override
            protected String[] doInBackground() throws Exception {
                try (ServerConnection connection =
                    new ServerConnection(host, port)) {

                    return connection.requestRoomList();
                }
            }

            @Override
            protected void done() {
                try {
                    String[] rooms = get();

                    for (String room : rooms) {
                        roomModel.addElement(room);
                    }

                    if (rooms.length == 0) {
                        roomModel.addElement("생성된 방이 없습니다.");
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

    private void createRoom() {
        String roomName = JOptionPane.showInputDialog(
            this, "생성할 방 이름을 입력하세요."
        );

        if (roomName == null || roomName.trim().isEmpty()) {
            return;
        }

        roomName = roomName.trim();

        if (roomModel.contains(roomName)) {
            JOptionPane.showMessageDialog(this, "이미 존재하는 방입니다.");
            return;
        }

        openLogin(roomName, true);
    }

    private void openLogin(String roomName, boolean createRoom) {
        String host = txtIpAddress.getText().trim();

        try {
            int port = Integer.parseInt(txtPortNumber.getText().trim());

            if (port < 49152 || port > 65535) {
                throw new NumberFormatException();
            }

            ClientLoginFrame loginFrame = new ClientLoginFrame(
                roomName,
                createRoom,
                host,
                port,
                (nickname, connection) -> {
                    dispose();
                    Main.startClient(nickname, connection);
                }
            );

            loginFrame.setVisible(true);
            setVisible(false);

        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "포트 번호를 확인하세요.");
        }
    }
}
