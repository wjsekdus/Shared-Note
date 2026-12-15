
package client.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.DefaultListModel;
import javax.swing.JList;
import javax.swing.JSeparator;
import javax.swing.border.TitledBorder;

import client.core.FeatureRegistry;
import client.core.HistoryManager;
import client.core.ObjectManager;
import client.core.ToolManager;
import client.network.ServerConnection;
import common.DrawingPermissionConfig;
import common.Feature;
import common.Message;
import common.RuleState;
import common.TimedTurnConfig;

public class MainFrame extends JFrame {

    private final ToolManager toolManager;
    private final HistoryManager historyManager;
    private final CanvasPanel canvasPanel;

    private final JPanel optionsArea = new JPanel(new BorderLayout());
    private final JPanel bottomPanel = new JPanel(new BorderLayout());

    private final DefaultListModel<String> participantModel =
        new DefaultListModel<>();

    private final JList<String> participantList =
        new JList<>(participantModel);

    // 실제 참여자 목록을 보관
    private final List<String> participantNames = new ArrayList<>();

    // 위쪽 그리기 허용 영역에 표시되는 인원수
    private int allowedParticipantCount;

    private TitledBorder participantBorder;

    private final String myUserName;
    private final ChatPanel chatPanel;
    private final ServerConnection connection;
    private final RulePanel rulePanel;

    private String ownerName;

    private RuleState currentRuleState;

    public MainFrame(
            FeatureRegistry featureRegistry,
            ObjectManager objectManager,
            ToolManager toolManager,
            HistoryManager historyManager,
            ServerConnection connection,
            String userName) {

        super("공유 낙서장");

        this.toolManager = toolManager;
        this.historyManager = historyManager;

        this.canvasPanel =
            new CanvasPanel(objectManager, toolManager, connection);

        this.chatPanel = new ChatPanel(connection, userName);
        this.myUserName = userName;
        this.connection = connection;
        this.rulePanel = new RulePanel(connection);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1200, 800);
        setLocationRelativeTo(null);

        add(createToolBar(featureRegistry), BorderLayout.NORTH);
        add(createParticipantPanel(), BorderLayout.WEST);
        add(canvasPanel, BorderLayout.CENTER);
        add(chatPanel, BorderLayout.EAST);

        optionsArea.setVisible(false);

        bottomPanel.add(rulePanel, BorderLayout.NORTH);
        bottomPanel.add(optionsArea, BorderLayout.CENTER);

        add(bottomPanel, BorderLayout.SOUTH);
    }

    private JPanel createParticipantPanel() {

        JPanel panel = new JPanel(new BorderLayout());

        participantBorder = new TitledBorder("참여자 (0)");

        panel.setBorder(participantBorder);
        panel.setPreferredSize(new Dimension(160, 0));

        participantList.setFocusable(false);

        // 참여자 목록 렌더링
        participantList.setCellRenderer(
            (list, value, index, isSelected, cellHasFocus) -> {

                String displayName =
                    escapeHtml(value);

                if (value.equalsIgnoreCase(ownerName)) {
                    displayName += " (방장)";
                }

                JLabel label;

                // 그리기 허용 영역의 첫 번째 사용자
                if (isSplitRule()
                        && index == 0
                        && allowedParticipantCount > 0) {

                    label = new JLabel(
                        "<html><b>[그리기 허용]</b><br>"
                        + displayName
                        + "</html>"
                    );

                // 그리기 금지 영역의 첫 번째 사용자
                } else if (isSplitRule()
                        && index == allowedParticipantCount
                        && index < participantModel.size()) {

                    label = new JLabel(
                        "<html><b>[그리기 금지]</b><br>"
                        + displayName
                        + "</html>"
                    );

                } else {
                    label = new JLabel(displayName);
                }

                if (isSelected) {
                    label.setOpaque(true);
                    label.setBackground(list.getSelectionBackground());
                    label.setForeground(list.getSelectionForeground());
                }

                return label;
            }
        );

        panel.add(
            new JScrollPane(participantList),
            BorderLayout.CENTER
        );

        // 우클릭 메뉴
        JPopupMenu popupMenu = new JPopupMenu();

        JMenuItem whisperItem = new JMenuItem("귓속말하기");
        JMenuItem moveToItem = new JMenuItem();
        JMenuItem permissionItem = new JMenuItem();
        JMenuItem transferOwnerItem = new JMenuItem("방장 위임");

        JSeparator permissionSeparator = new JSeparator();

        popupMenu.add(whisperItem);
        popupMenu.add(moveToItem);
        popupMenu.add(permissionSeparator);
        popupMenu.add(permissionItem);
        popupMenu.add(transferOwnerItem);

        // 귓속말
        whisperItem.addActionListener(e -> {

            String targetName = participantList.getSelectedValue();

            if (targetName != null
                    && !targetName.equalsIgnoreCase(myUserName)) {

                chatPanel.setWhisperTarget(targetName);
            }
        });

        // 커서 이동
        moveToItem.addActionListener(e -> {

            String targetName = participantList.getSelectedValue();

            if (targetName != null
                    && !targetName.equalsIgnoreCase(myUserName)) {

                canvasPanel.moveToRemoteCursor(targetName);
            }
        });

        // 그리기 권한 변경
        permissionItem.addActionListener(e -> {

            String targetName = participantList.getSelectedValue();

            if (targetName == null
                    || !isMyOwner()
                    || targetName.equalsIgnoreCase(myUserName)) {

                return;
            }

            boolean currentlyAllowed = isDrawAllowed(targetName);

            connection.send(
                Message.setDrawPermission(
                    targetName,
                    !currentlyAllowed
                )
            );
        });

        // 방장 위임
        transferOwnerItem.addActionListener(e -> {

            String targetName = participantList.getSelectedValue();

            if (targetName == null
                    || !isMyOwner()
                    || targetName.equalsIgnoreCase(myUserName)) {

                return;
            }

            int result = JOptionPane.showConfirmDialog(
                this,
                targetName + "님에게 방장을 위임하시겠습니까?",
                "방장 위임",
                JOptionPane.YES_NO_OPTION
            );

            if (result == JOptionPane.YES_OPTION) {
                connection.send(Message.transferOwner(targetName));
            }
        });

        // 참여자 목록 우클릭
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

                int index =
                    participantList.locationToIndex(e.getPoint());

                if (index < 0) {
                    return;
                }

                Rectangle bounds =
                    participantList.getCellBounds(index, index);

                if (bounds == null || !bounds.contains(e.getPoint())) {
                    return;
                }

                String selectedName =
                    participantModel.getElementAt(index);

                participantList.setSelectedIndex(index);

                moveToItem.setText(selectedName + "에게 이동");

                boolean isSelf =
                    selectedName.equalsIgnoreCase(myUserName);

                boolean isOwner = isMyOwner();

                // 본인에게는 우클릭 메뉴를 표시하지 않음
                if (isSelf) {
                    return;
                }

                transferOwnerItem.setVisible(isOwner);

                // 개별 그리기 권한 규칙일 때만 권한 메뉴 표시
                boolean showPermission =
                    isOwner && isIndividualPermissionRule();

                permissionSeparator.setVisible(showPermission);
                permissionItem.setVisible(showPermission);

                if (showPermission) {
                    permissionItem.setText(
                        isDrawAllowed(selectedName)
                            ? "그리기 금지"
                            : "그리기 허용"
                    );
                }

                popupMenu.show(
                    participantList,
                    e.getX(),
                    e.getY()
                );
            }
        });

        return panel;
    }

    // HTML 문자열에 특수문자가 포함된 경우 처리
    private String escapeHtml(String value) {

        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;");
    }

    private boolean isMyOwner() {

        return ownerName != null
            && ownerName.equalsIgnoreCase(myUserName);
    }

    private boolean isIndividualPermissionRule() {

        return currentRuleState != null
            && currentRuleState.getRuleConfig()
                instanceof DrawingPermissionConfig;
    }

    private boolean isTimedTurnRule() {

        return currentRuleState != null
            && currentRuleState.getRuleConfig()
                instanceof TimedTurnConfig;
    }

    // 목록을 두 영역으로 나눌 규칙인지 확인
    private boolean isSplitRule() {

        return isTimedTurnRule()
            || isIndividualPermissionRule();
    }

    // 특정 사용자가 현재 그릴 수 있는지 확인
    private boolean isDrawAllowed(String userName) {

        if (userName == null) {
            return false;
        }

        // 방장은 항상 그리기 허용
        if (userName.equalsIgnoreCase(ownerName)) {
            return true;
        }

        if (currentRuleState == null) {
            return true;
        }

        if (currentRuleState.getRuleConfig()
                instanceof DrawingPermissionConfig) {

            for (String allowed :
                    currentRuleState.getDrawAllowedUsers()) {

                if (allowed.equalsIgnoreCase(userName)) {
                    return true;
                }
            }

            return false;
        }

        return false;
    }

    // 시간제 턴 규칙까지 포함한 그리기 가능 여부
    private boolean canUserDraw(String userName) {

        if (userName == null) {
            return false;
        }

        if (currentRuleState == null
                || currentRuleState.getRuleConfig() == null) {
            return true;
        }

        if (isTimedTurnRule()) {

            String currentUser =
                currentRuleState.getCurrentTurnUser();

            return currentUser != null
                && currentUser.equalsIgnoreCase(userName);
        }

        if (isIndividualPermissionRule()) {
            return isDrawAllowed(userName);
        }

        // 일반 규칙
        return true;
    }

    // 현재 규칙에 맞춰 참여자 목록 재구성
    private void updateParticipantList() {

        participantModel.clear();

        if (!isSplitRule()) {

            allowedParticipantCount = 0;

            for (String name : participantNames) {
                participantModel.addElement(name);
            }

        } else {

            List<String> allowed = new ArrayList<>();
            List<String> denied = new ArrayList<>();

            for (String name : participantNames) {

                if (canUserDraw(name)) {
                    allowed.add(name);
                } else {
                    denied.add(name);
                }
            }

            // 허용된 사용자 먼저 추가
            for (String name : allowed) {
                participantModel.addElement(name);
            }

            allowedParticipantCount = allowed.size();

            // 금지된 사용자 나중에 추가
            for (String name : denied) {
                participantModel.addElement(name);
            }
        }

        participantList.clearSelection();
        participantList.repaint();
    }

    public void setRuleState(RuleState state) {

        currentRuleState = state;

        rulePanel.setRuleState(state);

        updateParticipantList();
    }

    public void addParticipant(String nickname) {

        boolean exists = participantNames.stream()
            .anyMatch(name -> name.equalsIgnoreCase(nickname));

        if (!exists) {

            participantNames.add(nickname);

            updateParticipantCount();
            updateParticipantList();
        }
    }

    public void removeParticipant(String nickname) {

        participantNames.removeIf(
            name -> name.equalsIgnoreCase(nickname)
        );

        updateParticipantCount();
        updateParticipantList();
    }

    private void updateParticipantCount() {

        participantBorder.setTitle(
            "참여자 (" + participantNames.size() + ")"
        );

        revalidate();
        repaint();
    }

    public void updateRemoteCursor(
            String userName, int x, int y) {

        canvasPanel.updateRemoteCursor(userName, x, y);
    }

    public void removeRemoteCursor(String userName) {
        canvasPanel.removeRemoteCursor(userName);
    }

    public void setOwner(String ownerName) {

        this.ownerName = ownerName;

        rulePanel.setOwner(isMyOwner());

        // 방장이 바뀌면 권한 표시도 갱신
        updateParticipantList();
    }

    public void moveToParticipantCursor(String userName) {
        canvasPanel.moveToRemoteCursor(userName);
    }

    public void addChatMessage(
            String userName,
            String text,
            String targetName) {

        chatPanel.addMessage(userName, text, targetName);
    }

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

    private JToolBar createToolBar(
            FeatureRegistry featureRegistry) {

        JToolBar toolBar = new JToolBar();

        toolBar.setFloatable(false);

        ButtonGroup toolGroup = new ButtonGroup();

        for (Feature feature : featureRegistry.getFeatures()) {

            JToggleButton toolButton =
                new JToggleButton(feature.getName());

            toolButton.addActionListener(e -> {

                toolManager.setCurrentTool(feature.createTool());

                showOptions(feature);
            });

            toolGroup.add(toolButton);
            toolBar.add(toolButton);
        }

        toolBar.addSeparator();

        JButton undoButton = new JButton("실행 취소");
        undoButton.addActionListener(e -> historyManager.undo());
        toolBar.add(undoButton);

        JButton redoButton = new JButton("다시 실행");
        redoButton.addActionListener(e -> historyManager.redo());
        toolBar.add(redoButton);

        toolBar.addSeparator();

        JButton homeButton = new JButton("처음 위치로");
        homeButton.addActionListener(e -> canvasPanel.resetView());
        toolBar.add(homeButton);

        return toolBar;
    }
}
