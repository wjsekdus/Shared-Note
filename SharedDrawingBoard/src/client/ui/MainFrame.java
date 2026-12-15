package client.ui;

import java.awt.BorderLayout;

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;

import client.core.FeatureRegistry;
import client.core.HistoryManager;
import client.core.ObjectManager;
import client.core.ToolManager;
import client.network.ServerConnection;
import common.Feature;
import common.Message;

import javax.swing.DefaultListModel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.border.TitledBorder;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
/**
 * 프로그램 기본 창. 상단에 도구 버튼과 실행 취소/다시 실행 버튼, 중앙에 캔버스를 배치한다.
 * 도구 버튼은 FeatureRegistry에 등록된 기능 목록으로 자동 생성되므로, 기능을 추가해도 이 클래스는 수정하지 않는다.
 */
public class MainFrame extends JFrame {

    private final ToolManager toolManager;
    private final HistoryManager historyManager;
    private final CanvasPanel canvasPanel;
    /** 창 아래쪽 설정 영역. 선택한 기능의 설정 패널을 담고, 설정이 없는 기능이면 숨긴다. */
    private final JPanel optionsArea = new JPanel(new BorderLayout());

    private TitledBorder participantBorder;
    // 접속자 목록
    private final DefaultListModel<String> participantModel = new DefaultListModel<>();
    private final JList<String> participantList = new JList<>(participantModel);
    private final String myUserName;
    private final ChatPanel chatPanel;
    private final ServerConnection connection;
    private String ownerName;
    
    public MainFrame(FeatureRegistry featureRegistry, ObjectManager objectManager,
                     ToolManager toolManager, HistoryManager historyManager, ServerConnection connection, String userName) {
        super("공유 낙서장");
        this.toolManager = toolManager;
        this.historyManager = historyManager;
        this.canvasPanel = new CanvasPanel(objectManager, toolManager, connection);
        this.chatPanel = new ChatPanel(connection, userName);
        this.myUserName = userName;
        this.connection = connection;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1200, 800);
        setLocationRelativeTo(null);

        add(createToolBar(featureRegistry), BorderLayout.NORTH);
        add(createParticipantPanel(), BorderLayout.WEST);  // 참가자 패널
        add(canvasPanel, BorderLayout.CENTER);
        add(chatPanel, BorderLayout.EAST);  // 채팅창
        optionsArea.setVisible(false);
        add(optionsArea, BorderLayout.SOUTH);
    }

    // 참여자 목록 패널
    private JPanel createParticipantPanel() {
        JPanel panel = new JPanel(new BorderLayout());

        participantBorder = new TitledBorder("참여자 (0)");
        panel.setBorder(participantBorder);
        panel.setPreferredSize(new Dimension(160, 0));

        participantList.setFocusable(false);
        participantList.setCellRenderer((list, value, index, isSelected, cellHasFocus) -> {
            JLabel label = new JLabel(value.equalsIgnoreCase(ownerName)? value + " (방장)": value);

            if (isSelected) {
                label.setOpaque(true);
                label.setBackground(list.getSelectionBackground());
                label.setForeground(list.getSelectionForeground());
            }

            return label;
        });
        panel.add(new JScrollPane(participantList), BorderLayout.CENTER);


        JPopupMenu popupMenu = new JPopupMenu();

        JMenuItem whisperItem = new JMenuItem("귓속말하기");
        JMenuItem moveToItem = new JMenuItem();
        JMenuItem transferOwnerItem = new JMenuItem("방장 위임");
        
        popupMenu.add(whisperItem);
        popupMenu.add(moveToItem);
        popupMenu.add(transferOwnerItem);

        // 귓속말하기 선택
        whisperItem.addActionListener(e -> {
            String targetName = participantList.getSelectedValue();

            if (targetName != null
                    && !targetName.equalsIgnoreCase(myUserName)) {
                chatPanel.setWhisperTarget(targetName);
            }
        });
        // 커서 위치로 이동
        moveToItem.addActionListener(e -> {
        	String targetName = participantList.getSelectedValue();
        	
        	if (targetName != null
        		 && !targetName.equalsIgnoreCase(myUserName)) {
        		canvasPanel.moveToRemoteCursor(targetName);
        	}
        });
        transferOwnerItem.addActionListener(e -> {
            String targetName = participantList.getSelectedValue();
            if (targetName != null
                    && ownerName.equalsIgnoreCase(myUserName)
                    && !targetName.equalsIgnoreCase(myUserName)) {

                int result = JOptionPane.showConfirmDialog(this, targetName + "님에게 방장을 위임하시겠습니까?",
                    "방장 위임", JOptionPane.YES_NO_OPTION
                );
                if (result == JOptionPane.YES_OPTION) {
                    connection.send(Message.transferOwner(targetName));
                }
            }
        });
        // 우클릭 이벤트
        participantList.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                showPopup(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                showPopup(e);
            }

            private void showPopup(MouseEvent e) {
                if (!e.isPopupTrigger()) {
                    return;
                }

                int index = participantList.locationToIndex(e.getPoint());

                if (index < 0) {
                    return;
                }
                
                Rectangle bounds =
                    participantList.getCellBounds(index, index);

                if (!bounds.contains(e.getPoint())) {
                    return;
                }

                String selectedName = participantModel.getElementAt(index);
                moveToItem.setText(selectedName + "에게 이동");
                
               
                // 본인에게는 불가능
                if (selectedName.equalsIgnoreCase(myUserName)) {
                    return;
                }
                
                boolean isOwner = myUserName.equalsIgnoreCase(ownerName);
            	transferOwnerItem.setVisible(isOwner && !selectedName.equalsIgnoreCase(myUserName));
            	
                participantList.setSelectedIndex(index);
                popupMenu.show(participantList, e.getX(), e.getY());
            }
        });

        return panel;
    }
     
    // 참여자 추가
    public void addParticipant(String nickname) {
        if (!participantModel.contains(nickname)) {
            participantModel.addElement(nickname);
            updateParticipantCount();
        }
    }
    // 참여자 삭제
    public void removeParticipant(String nickname) {
        if (participantModel.removeElement(nickname)) {
            updateParticipantCount();
        }
    }
    // 참여자 수 업데이트
    private void updateParticipantCount() {
        participantBorder.setTitle("참여자 (" + participantModel.getSize() + ")");
        revalidate();
        repaint();
    }
    
    // 다른 사용자의 커서 위치 갱신
    public void updateRemoteCursor(String userName, int x, int y) {
        canvasPanel.updateRemoteCursor(userName, x, y);
    }
    // 사용자가 퇴장했을 때 커서 제거
    public void removeRemoteCursor(String userName) {
        canvasPanel.removeRemoteCursor(userName);
    }
    // 방장 변경
    public void setOwner(String ownerName) {
        this.ownerName = ownerName;
        participantList.repaint();
    }
    // 특정 참여자의 커서 위치로 이동
    public void moveToParticipantCursor(String userName) {
        canvasPanel.moveToRemoteCursor(userName);
    }
    
    // 채팅 메시지 표시
    public void addChatMessage(String userName, String text, String targetName) {
        chatPanel.addMessage(userName, text, targetName);
    }
    /** 선택한 기능의 설정 패널을 아래쪽에 보여 준다. */
    private void showOptions(Feature feature) {
        JComponent options = feature.getOptionsPanel();
        optionsArea.removeAll();
        if (options != null) {
            optionsArea.add(options, BorderLayout.CENTER);
        }
        optionsArea.setVisible(options != null);
        optionsArea.revalidate();
        optionsArea.repaint();
    }

    private JToolBar createToolBar(FeatureRegistry featureRegistry) {
        JToolBar toolBar = new JToolBar();
        toolBar.setFloatable(false);

        ButtonGroup toolGroup = new ButtonGroup();
        for (Feature feature : featureRegistry.getFeatures()) {
            JToggleButton toolButton = new JToggleButton(feature.getName());
            toolButton.addActionListener(e -> {
                toolManager.setCurrentTool(feature.createTool());
                showOptions(feature);
            });
            toolGroup.add(toolButton);
            toolBar.add(toolButton);
        }

        toolBar.addSeparator();

        JButton undoButton = new JButton("실행 취소");
        // 서버에 요청만 보낸다. 화면은 서버가 결과(APPLY)를 보내올 때 다시 그려진다.
        undoButton.addActionListener(e -> historyManager.undo());
        toolBar.add(undoButton);

        JButton redoButton = new JButton("다시 실행");
        redoButton.addActionListener(e -> historyManager.redo());
        toolBar.add(redoButton);

        toolBar.addSeparator();

        // 무한 캔버스에서 길을 잃었을 때 캔버스 원점이 보이는 처음 화면으로 돌아간다 (내 화면에만 적용).
        JButton homeButton = new JButton("처음 위치로");
        homeButton.addActionListener(e -> canvasPanel.resetView());
        toolBar.add(homeButton);

        return toolBar;
    }
}
