package server;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import server.ui.ServerFrame;

/**
 * 서버 프로그램의 시작점.
 * UI와 Controller를 생성하고 연결한다.
 */
public class Server {

    // 서버 프로그램의 메인 창
    private final JFrame frame;

    // 서버 로그와 시작 버튼을 담당하는 UI
    private final ServerFrame serverFrame;

    // 서버 실행 및 클라이언트 연결 관리를 담당하는 컨트롤러
    private final ServerController controller;

    /*
     * 프로그램 시작점
     */
    public static void main(String[] args) {

        // Swing UI 생성 및 변경 작업은 이벤트 처리 스레드(EDT)에서 실행
        SwingUtilities.invokeLater(() -> {

            // 서버 객체 생성
            Server server = new Server();

            // 서버 화면 표시
            server.show();
        });

    }

    /*
     * 생성자
     * 서버 화면과 서버 컨트롤러를 생성하고 서로 연결
     */
    public Server() {

        // 서버 프로그램의 메인 창 생성
        frame = new JFrame("Shared Drawing Server");

        // 창을 닫으면 프로그램 종료
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // 창의 위치와 크기 설정
        frame.setBounds(100, 100, 338, 386);

        // 서버 화면 생성
        // 서버 시작 버튼을 누르면 startServer() 실행
        serverFrame = new ServerFrame(this::startServer);

        // 메인 창에 서버 화면 배치
        frame.setContentPane(serverFrame);

        // 서버 컨트롤러 생성
        // 서버 로그가 발생하면 appendText()를 통해 화면에 출력
        controller = new ServerController(this::appendText);
    }

    // 서버 프로그램의 메인 창을 화면에 표시
    public void show() {
        frame.setVisible(true);
    }

    /*
     * 서버 시작 버튼을 눌렀을 때 실행되는 메서드
     */
    private void startServer() {

        try {
            // 컨트롤러에 서버 시작 요청
            controller.startServer();

            // 서버 시작 성공 시 UI에 실행 중 상태 표시
            serverFrame.setServerRunning();

        } catch (NumberFormatException e) {

            // 포트 번호가 숫자로 변환되지 않는 경우 오류 메시지 표시
            JOptionPane.showMessageDialog(
                frame,
                "포트 번호가 잘못 입력되었습니다"
            );

        } catch (java.io.IOException e) {

            // 서버 시작 중 입출력 오류가 발생하면 로그 출력
            appendText("Server Start Failed: " + e.getMessage());

            // 서버 시작 실패 메시지 표시
            JOptionPane.showMessageDialog(frame, "서버 시작 실패");
        }
    }

    /*
     * 서버 로그를 화면에 출력하는 메서드
     * message: 출력할 로그 내용
     */
    private void appendText(String message) {

        // ServerFrame의 로그 출력 기능 호출
        serverFrame.appendText(message);
    }

}