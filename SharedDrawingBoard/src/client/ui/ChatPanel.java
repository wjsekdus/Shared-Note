
package client.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.border.TitledBorder;
import javax.swing.text.BadLocationException;
import javax.swing.text.Style;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

import client.network.ServerConnection;
import common.Message;

public class ChatPanel extends JPanel {

    private final ServerConnection connection;
    private final String myUserName;

    private final JTextPane chatArea = new JTextPane();
    private final JTextArea inputField = new JTextArea(1, 15);

    // 현재 귓속말 대상
    private String whisperTarget = null;

    private final JPanel whisperPanel = new JPanel(new BorderLayout());
    private final JLabel whisperLabel = new JLabel();
    private final JButton cancelButton = new JButton("취소");

    public ChatPanel(ServerConnection connection, String userName) {
        this.connection = connection;
        this.myUserName = userName;

        setLayout(new BorderLayout());
        setBorder(new TitledBorder("채팅"));
        setPreferredSize(new java.awt.Dimension(250, 0));

        // 채팅 내역
        chatArea.setEditable(false);

        add(new JScrollPane(chatArea), BorderLayout.CENTER);

        // 입력 영역
        JPanel inputPanel = new JPanel(new BorderLayout());

        JButton sendButton = new JButton("전송");

        // 귓속말 표시 영역
        whisperPanel.add(whisperLabel, BorderLayout.CENTER);
        whisperPanel.add(cancelButton, BorderLayout.EAST);
        whisperPanel.setVisible(false);

        inputPanel.add(whisperPanel, BorderLayout.NORTH);
        inputField.setLineWrap(true);
        inputField.setWrapStyleWord(true);

        inputPanel.add(new JScrollPane(inputField), BorderLayout.CENTER);
        inputPanel.add(sendButton, BorderLayout.EAST);

        add(inputPanel, BorderLayout.SOUTH);

        // 이벤트
        sendButton.addActionListener(e -> sendMessage());
        //inputField.addActionListener(e -> sendMessage());
        cancelButton.addActionListener(e -> cancelWhisper());
    }

    // 귓속말 대상 설정
    public void setWhisperTarget(String targetName) {
        whisperTarget = targetName;

        whisperLabel.setText("귓속말 대상: " + targetName);
        whisperPanel.setVisible(true);

        inputField.requestFocusInWindow();
        revalidate();
    }

    // 귓속말 취소
    private void cancelWhisper() {
        whisperTarget = null;
        whisperPanel.setVisible(false);

        inputField.requestFocusInWindow();
        revalidate();
    }

    // 메시지 전송
    private void sendMessage() {
        String text = inputField.getText().trim();

        if (text.isEmpty()) {
            return;
        }

        connection.send(Message.chat(
            null,
            text,
            whisperTarget
        ));

        inputField.setText("");
    }

    // 채팅 내역 추가
    public void addMessage(String userName, String text, String targetName) {
        StyledDocument doc = chatArea.getStyledDocument();

        // 시간 스타일
        Style timeStyle = chatArea.addStyle("time", null);
        StyleConstants.setForeground(timeStyle, Color.LIGHT_GRAY);
        StyleConstants.setFontSize(timeStyle, 10);

        // 일반 메시지 스타일
        Style messageStyle = chatArea.addStyle("message", null);
        StyleConstants.setFontSize(messageStyle, 13);
        // 귓속말 메시지 스타일
        Style whisperStyle = chatArea.addStyle("whisper", null);
        StyleConstants.setForeground(whisperStyle, new Color(0, 51, 150));
        StyleConstants.setFontSize(whisperStyle, 13);

        String time = LocalTime.now()
                .format(DateTimeFormatter.ofPattern("HH:mm"));

        try {
            String message;
            Style style;
            if (targetName == null) {
                message = "[일반] " + userName + ": " + text;
                style = messageStyle;
            } else if (userName.equalsIgnoreCase(myUserName)) {
                message = "[귓속말] 나 → " + targetName + ": " + text;
                style = whisperStyle;
            } else {
                message = "[귓속말] 나 ← " + userName + ": " + text;
                style = whisperStyle;
            }

            doc.insertString(doc.getLength(), message, style);
            doc.insertString(doc.getLength(), " [" + time + "] \n", timeStyle);
            chatArea.setCaretPosition(doc.getLength());

        } catch (BadLocationException e) {
            e.printStackTrace();
        }
    }
}