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

/*
 * 채팅 화면을 담당하는 패널.
 * 일반 채팅과 특정 사용자에게만 메시지를 보내는 귓속말 기능을 제공한다.
 */
public class ChatPanel extends JPanel {

    // 서버와 통신하기 위한 연결 객체
    private final ServerConnection connection;

    // 현재 클라이언트에 접속한 사용자의 이름
    private final String myUserName;

    // 채팅 메시지를 출력하는 영역
    private final JTextPane chatArea = new JTextPane();

    // 메시지를 입력하는 영역
    private final JTextArea inputField = new JTextArea(1, 15);

    // 현재 귓속말 대상 (null이면 일반 채팅)
    private String whisperTarget = null;

    // 귓속말 대상과 취소 버튼을 표시하는 패널
    private final JPanel whisperPanel = new JPanel(new BorderLayout());

    // 현재 귓속말 대상을 표시하는 라벨
    private final JLabel whisperLabel = new JLabel();

    // 귓속말을 취소하는 버튼
    private final JButton cancelButton = new JButton("취소");

    /*
     * 채팅 패널 초기화.
     * 채팅 내역, 메시지 입력 영역, 귓속말 표시 영역을 배치하고
     * 버튼에 이벤트 리스너를 등록한다.
     */
    public ChatPanel(ServerConnection connection, String userName) {

        this.connection = connection;
        this.myUserName = userName;

        setLayout(new BorderLayout());
        setBorder(new TitledBorder("채팅"));
        setPreferredSize(new java.awt.Dimension(250, 0));

        // 채팅 내역 영역: 사용자가 직접 수정할 수 없도록 설정
        chatArea.setEditable(false);
        add(new JScrollPane(chatArea), BorderLayout.CENTER);

        // 메시지 입력 영역과 전송 버튼을 배치할 패널
        JPanel inputPanel = new JPanel(new BorderLayout());
        JButton sendButton = new JButton("전송");

        // 귓속말 대상 표시 영역
        whisperPanel.add(whisperLabel, BorderLayout.CENTER);
        whisperPanel.add(cancelButton, BorderLayout.EAST);

        // 처음에는 귓속말을 사용하지 않으므로 숨김
        whisperPanel.setVisible(false);
        inputPanel.add(whisperPanel, BorderLayout.NORTH);

        // 입력창에서 줄바꿈을 허용하고 단어 단위로 줄을 나누도록 설정
        inputField.setLineWrap(true);
        inputField.setWrapStyleWord(true);

        inputPanel.add(new JScrollPane(inputField), BorderLayout.CENTER);
        inputPanel.add(sendButton, BorderLayout.EAST);

        add(inputPanel, BorderLayout.SOUTH);

        // 전송 버튼을 누르면 메시지 전송
        sendButton.addActionListener(e -> sendMessage());

        // Enter 키로 전송하는 기능은 현재 비활성화
        // inputField.addActionListener(e -> sendMessage());

        // 취소 버튼을 누르면 귓속말 해제
        cancelButton.addActionListener(e -> cancelWhisper());
    }

    /*
     * 귓속말 대상 설정.
     * 지정한 사용자에게만 메시지를 보내도록 대상을 저장하고
     * 입력 영역 위에 귓속말 대상 정보를 표시한다.
     */
    public void setWhisperTarget(String targetName) {

        whisperTarget = targetName;
        whisperLabel.setText("귓속말 대상: " + targetName);

        whisperPanel.setVisible(true);
        inputField.requestFocusInWindow();

        // 컴포넌트의 표시 상태가 변경되었으므로 레이아웃 갱신
        revalidate();
    }

    /*
     * 귓속말 취소.
     * 귓속말 대상을 null로 변경하여 일반 채팅 상태로 돌아간다.
     */
    private void cancelWhisper() {

        whisperTarget = null;
        whisperPanel.setVisible(false);

        inputField.requestFocusInWindow();
        revalidate();
    }

    /*
     * 입력한 메시지를 서버로 전송.
     * 입력 내용이 비어 있으면 전송하지 않고,
     * 귓속말 대상이 설정되어 있다면 해당 사용자에게만 전달한다.
     */
    private void sendMessage() {

        // 앞뒤 공백을 제거한 메시지 내용
        String text = inputField.getText().trim();

        // 빈 메시지는 전송하지 않음
        if (text.isEmpty()) {
            return;
        }

        // 채팅 메시지를 생성하여 서버로 전송
        // 첫 번째 인자는 서버에서 발신자를 설정하므로 null 전달
        // 세 번째 인자는 귓속말 대상이며, null이면 일반 채팅
        connection.send(Message.chat(
            null,
            text,
            whisperTarget
        ));

        // 전송 후 입력창 초기화
        inputField.setText("");
    }

    /*
     * 새로운 채팅 메시지를 화면에 추가.
     * 일반 채팅과 귓속말을 구분하여 서로 다른 스타일로 표시한다.
     */
    public void addMessage(String userName, String text, String targetName) {

        // 채팅 내용을 편집할 수 있는 문서 객체
        StyledDocument doc = chatArea.getStyledDocument();

        // 시간 표시 스타일: 연한 회색, 작은 글씨
        Style timeStyle = chatArea.addStyle("time", null);
        StyleConstants.setForeground(timeStyle, Color.LIGHT_GRAY);
        StyleConstants.setFontSize(timeStyle, 10);

        // 일반 메시지 스타일
        Style messageStyle = chatArea.addStyle("message", null);
        StyleConstants.setFontSize(messageStyle, 13);

        // 귓속말 메시지 스타일: 파란색 글씨
        Style whisperStyle = chatArea.addStyle("whisper", null);
        StyleConstants.setForeground(whisperStyle, new Color(0, 51, 150));
        StyleConstants.setFontSize(whisperStyle, 13);

        // 현재 시간을 HH:mm 형식으로 가져옴
        String time = LocalTime.now()
                .format(DateTimeFormatter.ofPattern("HH:mm"));

        try {
            String message;
            Style style;

            // 귓속말 대상이 없으면 일반 채팅
            if (targetName == null) {
                message = "[일반] " + userName + ": " + text;
                style = messageStyle;
            }
            // 내가 보낸 귓속말이면 수신자 방향으로 표시
            else if (userName.equalsIgnoreCase(myUserName)) {
                message = "[귓속말] 나 → " + targetName + ": " + text;
                style = whisperStyle;
            }
            // 다른 사용자가 나에게 보낸 귓속말이면 발신자 방향으로 표시
            else {
                message = "[귓속말] 나 ← " + userName + ": " + text;
                style = whisperStyle;
            }

            // 채팅 문서의 마지막 위치에 메시지 추가
            doc.insertString(doc.getLength(), message, style);

            // 메시지 뒤에 전송 시간 추가
            doc.insertString(doc.getLength(), " [" + time + "] \n", timeStyle);

            // 스크롤 위치를 가장 마지막 메시지로 이동
            chatArea.setCaretPosition(doc.getLength());

        } catch (BadLocationException e) {
            // 문서에 메시지를 삽입하는 과정에서 발생한 예외 출력
            e.printStackTrace();
        }
    }
}