package server.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;

public class ServerFrame extends JPanel {

    private static final long serialVersionUID = 1L;

    // 서버의 실행 로그를 화면에 출력하는 텍스트 영역
    private final JTextArea textArea;

    // 서버 시작 버튼
    private final JButton btnServerStart;

    /*
     * 서버 화면을 구성하는 생성자
     * startAction: 서버 시작 버튼을 눌렀을 때 실행할 작업
     */
    public ServerFrame(Runnable startAction) {

        // 패널 안쪽 여백 설정
        setBorder(new EmptyBorder(5, 5, 5, 5));

        // 컴포넌트의 위치와 크기를 직접 지정하기 위해 레이아웃을 사용하지 않음
        setLayout(null);

        // 로그를 스크롤해서 볼 수 있도록 스크롤 패널 생성
        JScrollPane scrollPane = new JScrollPane();

        // 스크롤 패널의 위치와 크기 설정
        scrollPane.setBounds(12, 10, 300, 280);
        add(scrollPane);

        // 서버 로그를 출력할 텍스트 영역 생성
        textArea = new JTextArea();

        // 사용자가 로그 내용을 직접 수정하지 못하도록 설정
        textArea.setEditable(false);

        // 텍스트 영역을 스크롤 패널 내부에 배치
        scrollPane.setViewportView(textArea);

        // 서버 시작 버튼 생성
        btnServerStart = new JButton("Server Start");

        // 버튼의 위치와 크기 설정
        btnServerStart.setBounds(12, 300, 300, 35);
        add(btnServerStart);

        // 버튼을 클릭하면 전달받은 서버 시작 작업 실행
        btnServerStart.addActionListener(e -> startAction.run());
    }

    /*
     * 서버 로그를 화면에 추가하는 메서드
     * str: 출력할 로그 내용
     */
    public void appendText(String str) {

        // Swing 컴포넌트 변경은 이벤트 처리 스레드(EDT)에서 수행
        SwingUtilities.invokeLater(() -> {

            // 전달받은 문자열을 텍스트 영역에 추가하고 줄바꿈
            textArea.append(str + "\n");

            // 커서를 마지막 줄로 이동하여 새 로그가 보이도록 설정
            textArea.setCaretPosition(
                textArea.getDocument().getLength()
            );
        });
    }

    // 서버가 실행 중임을 화면에 표시하는 메서드
    public void setServerRunning() {

        // 버튼의 문구를 서버 실행 중으로 변경
        btnServerStart.setText("Server Running...");

        // 서버가 이미 실행 중이므로 버튼 비활성화
        btnServerStart.setEnabled(false);
    }

}