package server;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.*;
import javax.swing.border.EmptyBorder;

import common.Message;
import common.Operation;
/*
 클라이언트 접속(별도 스레드), 작업 처리, Undo/Redo 담당
 작업을 해석하지 않고 순서만 정해 그대로 전달
*/
public class Server extends JFrame {
	private static final long serialVersionUID = 1L;
    private final List<ClientHandler> clients = new ArrayList<>();  // 클라이언트

    private final Map<String, Operation> currentObjects = new LinkedHashMap<>();  // 지금까지 실행된 모든 작업 기록

    private final Deque<Message> undoStack = new ArrayDeque<>();  // 공용 Undo 스택
    private final Deque<Message> redoStack = new ArrayDeque<>();  // 공용 Redo 스택

    private JTextArea textArea;
    private JTextField txtPortNumber;
    private JButton btnServerStart;

    private ServerSocket serverSocket;
    private volatile boolean running = false;  // 실행 플래그

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {  // 메인 스레드에서 실행하지 않고, GUI 처리 전담 큐에 넣어 순서대로 안전하게 실행
            Server server = new Server();  //서버 창 객체 생성
            server.setVisible(true);  // 화면에 표시
        });
    }

    public Server() {
        setTitle("Shared Drawing Server");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);  // 창 닫기 시 프로세스 종료하도록 설정
        setBounds(100, 100, 338, 386);  // (x, y, w, h) <- 화면 왼쪽 상단 모서리 (0, 0)
       
        JPanel contentPane = new JPanel();
        contentPane.setBorder(new EmptyBorder(5, 5, 5, 5));  // (위, 왼쪽, 아래, 오른쪽) -> 테두리에 5픽셀씩 안쪽 여백
        setContentPane(contentPane);
        contentPane.setLayout(null);  // 절대 배치

        JScrollPane scrollPane = new JScrollPane();
        scrollPane.setBounds(12, 10, 300, 244);
        contentPane.add(scrollPane);

        textArea = new JTextArea();
        textArea.setEditable(false);
        scrollPane.setViewportView(textArea);

        JLabel lblNewLabel = new JLabel("Port Number");
        lblNewLabel.setBounds(12, 264, 87, 26);
        contentPane.add(lblNewLabel);

        txtPortNumber = new JTextField();
        txtPortNumber.setHorizontalAlignment(SwingConstants.CENTER);
        txtPortNumber.setText(Message.PORT);
        txtPortNumber.setBounds(111, 264, 199, 26);
        contentPane.add(txtPortNumber);
        txtPortNumber.setColumns(10);

        btnServerStart = new JButton("Server Start");
        btnServerStart.setBounds(12, 300, 300, 35);
        contentPane.add(btnServerStart);

        btnServerStart.addActionListener(e -> startServer());
    }

    // 서버 시작
    private void startServer() {
        try {
            int port = Integer.parseInt(txtPortNumber.getText());  // 포트 번호
            if (port < 49152 || port > 65535) {
                throw new NumberFormatException();
            }
            serverSocket = new ServerSocket(port);  // 서버 소켓
            running = true;  // 실행 플래그

            AppendText("Server Running... Port: " + port);

            btnServerStart.setText("Server Running...");
            btnServerStart.setEnabled(false);
            txtPortNumber.setEnabled(false);

            // 클라이언트 접속 대기 스레드
            Thread acceptThread = new Thread(
                this::acceptClients, "Server-Accept"
            );
            acceptThread.start();
            
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "포트 번호는 49152~65535 사이의 숫자로 입력해주세요.");
            
        } catch (IOException e) {
            AppendText("Server Start Failed: " + e.getMessage());
            JOptionPane.showMessageDialog(this, "서버 시작 실패");
        }
    }

    // 클라이언트 접속 대기
    private void acceptClients() {
        while (running) {  // 실행 플래그
            try {
                Socket socket = serverSocket.accept();

                AppendText("Client Connected: "
                        + socket.getRemoteSocketAddress());  // 상대방의 IP 주소와 포트 번호 반환

                ClientHandler client = new ClientHandler(socket, this);
                new Thread(client,
                        "client-" + socket.getPort()).start();  // ClientHandler 스레드 생성 및 시작

            } catch (SocketException e) {
                if (running) {
                    AppendText("Server Socket Error: " + e.getMessage());
                }
                break;

            } catch (IOException e) {
                AppendText("Connection Error: " + e.getMessage());
            }
        }
    }

    // 새 클라이언트 추가 (server.ClientHandler.run()에서 사용)
    synchronized boolean addClient(ClientHandler client, String userName) {
    	// 닉네임 중복 검사
        for (ClientHandler existing : clients) {
            if (existing.getUserName().equalsIgnoreCase(userName)) {
                client.send(Message.joinRejected());
                return false;
            }
        }

        // 접속 승인
        client.send(Message.joinAccepted());

        // 새 클라이언트에게 기존 접속자 목록 전달
        for (ClientHandler existing : clients) {
            client.send(Message.join(existing.getUserName()));
        }

        // 현재 캔버스 객체 전달
        for (Operation operation : currentObjects.values()) {
            client.send(Message.apply(operation));
        }

        clients.add(client);

        // 모든 클라이언트에게 새 사용자 접속 알림
        for (ClientHandler existing : clients) {
            existing.send(Message.join(userName));
        }

        AppendText(userName + " joined! Total: " + clients.size());

        return true;
    }
    
    // 클라이언트 삭제
    synchronized void removeClient(ClientHandler client) {
        // 실제 목록에 등록되어 있었던 경우에만
        if (clients.remove(client)) {
            // 나머지 클라이언트에게 퇴장 알림
            for (ClientHandler existing : clients) {
            	existing.send(Message.leave(client.getUserName()));
            }
            AppendText(client.getUserName()
                    + " left. Total: " + clients.size());
        }
    }

    // 메시지 처리
    synchronized void handle(Message message, ClientHandler sender) {

        switch (message.getType()) {  // 프로토콜
            case CHANGE -> {
                if (message.getOperation() == null
                        || message.getUndoOperation() == null) {
                    return;
                }

                undoStack.push(message);
                redoStack.clear();
                
                broadcast(message.getOperation());
            }

            case UNDO -> {
                Message change = undoStack.poll();

                if (change != null) {
                    redoStack.push(change);
                    
                    broadcast(change.getUndoOperation());
                }
            }

            case REDO -> {
                Message change = redoStack.poll();

                if (change != null) {
                    undoStack.push(change);
                    
                    broadcast(change.getOperation());
                }
            }

            case CURSOR_MOVE -> {
                if (message == null || sender == null) {
                    return;
                }
                String userName = sender.getUserName();

                Message cursorMessage = Message.cursorApply(userName, message.getX(), message.getY());

                // 발신자를 제외한 모든 클라이언트에게 전달
                for (ClientHandler client : clients) {
                    if (client != sender) {
                        client.send(cursorMessage);
                    }
                }
            }
            case CHAT -> {
                if (sender == null
                        || message.getChatText() == null
                        || message.getChatText().isBlank()) {
                    return;
                }

                // 실제 발신자의 닉네임 사용
                Message chatMessage = Message.chat(
                    sender.getUserName(),
                    message.getChatText().trim(),
                    null
                );

                // 모든 클라이언트에게 채팅 전달
                for (ClientHandler client : clients) {
                    client.send(chatMessage);
                }
            }
            default -> {
                
            }
        }
    }

    // 모든 클라이언트에 작업 전달
    private void broadcast(Operation operation) {
    	 // 서버의 현재 객체 상태 갱신
        switch (operation.getKind()) {
            case ADD, UPDATE ->
                currentObjects.put(operation.getObjectId(), operation.toSnapshot());

            case REMOVE ->
                currentObjects.remove(operation.getObjectId());
        }
        
        // 모든 클라이언트에 작업 전달
        Message message = Message.apply(operation);
        for (ClientHandler client : clients) {
            client.send(message);
        }
    }
    
    // 로그 출력
    private void AppendText(String str) {
        SwingUtilities.invokeLater(() -> {
            textArea.append(str + "\n");
            textArea.setCaretPosition(textArea.getDocument().getLength());
        });
    }
}