package client.ui;

import java.awt.BorderLayout;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.TitledBorder;

import client.network.ServerConnection;
import common.Message;

public class ChatPanel extends JPanel {

    private final ServerConnection connection;

    private final JTextArea chatArea = new JTextArea();
    private final JTextField inputField = new JTextField();

    public ChatPanel(ServerConnection connection) {
        this.connection = connection;

        setLayout(new BorderLayout());
        setBorder(new TitledBorder("채팅"));

        setPreferredSize(new java.awt.Dimension(250, 0));

        // 채팅 내역
        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);

        add(new JScrollPane(chatArea), BorderLayout.CENTER);

        // 입력 영역
        JPanel inputPanel = new JPanel(new BorderLayout());

        JButton sendButton = new JButton("전송");

        inputPanel.add(inputField, BorderLayout.CENTER);
        inputPanel.add(sendButton, BorderLayout.EAST);

        add(inputPanel, BorderLayout.SOUTH);

        // 전송 버튼 및 Enter 키
        sendButton.addActionListener(e -> sendMessage());
        inputField.addActionListener(e -> sendMessage());
    }

    // 메시지 전송
    private void sendMessage() {
        String text = inputField.getText().trim();

        if (text.isEmpty()) {
            return;
        }

        connection.send(Message.chat(null, text, null));

        inputField.setText("");
    }

    // 채팅 내역 추가
    public void addMessage(String userName, String text) {
        chatArea.append(userName + ": " + text + "\n");

        chatArea.setCaretPosition(
            chatArea.getDocument().getLength()
        );
    }
}