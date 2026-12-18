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

/*
 * 공유 낙서장의 메인 화면을 담당하는 프레임.
 * 캔버스, 채팅, 참여자 목록, 도구 모음, 규칙 설정 영역을 구성한다.
 * 참여자 관리 및 그리기 권한에 따른 화면 갱신도 담당한다.
 */
public class MainFrame extends JFrame {

    // 현재 선택된 도구를 관리하는 객체
    private final ToolManager toolManager;

    // 실행 취소 및 다시 실행을 관리하는 객체
    private final HistoryManager historyManager;

    // 그림을 표시하고 그리기 작업을 처리하는 캔버스
    private final CanvasPanel canvasPanel;

    // 선택한 도구의 추가 옵션을 표시하는 영역
    private final JPanel optionsArea = new JPanel(new BorderLayout());

    // 규칙 패널과 도구 옵션 영역을 배치하는 하단 패널
    private final JPanel bottomPanel = new JPanel(new BorderLayout());

    // 참여자 목록의 데이터를 관리하는 모델
    private final DefaultListModel<String> participantModel =
        new DefaultListModel<>();

    // 참여자 목록을 화면에 표시하는 컴포넌트
    private final JList<String> participantList =
        new JList<>(participantModel);

    // 실제 참여자 이름을 보관하는 목록
    private final List<String> participantNames = new ArrayList<>();

    // 그리기 허용 영역에 속한 참여자 수
    // 참여자 목록에서 허용 그룹과 금지 그룹을 구분하는 데 사용
    private int allowedParticipantCount;

    // 참여자 수를 제목에 표시하는 테두리
    private TitledBorder participantBorder;

    // 현재 클라이언트에 접속한 사용자의 이름
    private final String myUserName;

    // 채팅 기능을 담당하는 패널
    private final ChatPanel chatPanel;

    // 서버와 통신하기 위한 연결 객체
    private final ServerConnection connection;

    // 방의 규칙 설정 및 상태를 표시하는 패널
    private final RulePanel rulePanel;

    // 현재 방장 이름
    private String ownerName;
    private final JButton paperButton = new JButton("바탕");
    private common.BoardBackground paper = common.BoardBackground.PLAIN;

    public void updateBackground(common.BoardBackground next) {
        if (next == null) return;
        paper = next;
        canvasPanel.setPaper(next);
        updatePaperButton();
    }

    private void updatePaperButton() {
        paperButton.setEnabled(isMyOwner());
        paperButton.setToolTipText("바탕 · " + paper.label + (isMyOwner() ? "" : " (방장만 변경 가능)"));
    }

    private void choosePaper() {
        if (!isMyOwner()) return;
        JPopupMenu popup = new JPopupMenu();
        ButtonGroup choices = new ButtonGroup();
        for (var value : common.BoardBackground.values()) {
            var item = new javax.swing.JRadioButtonMenuItem(value.label, value == paper);
            item.addActionListener(e -> {
                if (isMyOwner() && value != paper) connection.send(Message.setBackground(value));
            });
            choices.add(item);
            popup.add(item);
        }
        popup.show(paperButton, 0, paperButton.getHeight());
    }

    // 서버로부터 전달받은 현재 방의 규칙 상태
    private RuleState currentRuleState;

    /*
     * 메인 화면 초기화.
     * 각 기능을 담당하는 패널과 관리자를 생성하고 화면에 배치한다.
     */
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

        // 캔버스와 채팅 패널 생성
        this.canvasPanel =
            new CanvasPanel(objectManager, toolManager, connection);
        this.chatPanel = new ChatPanel(connection, userName);

        this.myUserName = userName;
        this.connection = connection;

        // 방 규칙을 표시하고 변경하는 패널
        this.rulePanel = new RulePanel(connection);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1200, 800);
        setLocationRelativeTo(null);

        // 각 영역을 화면에 배치
        add(createToolBar(featureRegistry), BorderLayout.NORTH);
        add(createParticipantPanel(), BorderLayout.WEST);
        add(canvasPanel, BorderLayout.CENTER);
        add(chatPanel, BorderLayout.EAST);

        // 도구를 선택하기 전까지 옵션 영역은 숨김
        optionsArea.setVisible(false);

        // 하단에 규칙 패널과 도구 옵션 영역 배치
        bottomPanel.add(rulePanel, BorderLayout.NORTH);
        bottomPanel.add(optionsArea, BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);
    }

    /*
     * 참여자 목록 패널 생성.
     * 참여자 목록과 우클릭 메뉴를 구성한다.
     */
    private JPanel createParticipantPanel() {

        JPanel panel = new JPanel(new BorderLayout());

        // 참여자 수를 제목에 표시
        participantBorder = new TitledBorder("참여자 (0)");
        panel.setBorder(participantBorder);
        panel.setPreferredSize(new Dimension(160, 0));

        // 목록 항목에 포커스 테두리가 표시되지 않도록 설정
        participantList.setFocusable(false);

        // 참여자 목록을 화면에 표시하는 방식 지정
        participantList.setCellRenderer(
            (list, value, index, isSelected, cellHasFocus) -> {

                // 사용자 이름에 HTML 특수문자가 포함된 경우를 대비해 변환
                String displayName =
                    escapeHtml(value);

                // 현재 방장인 사용자 이름 뒤에 방장 표시 추가
                if (value.equalsIgnoreCase(ownerName)) {
                    displayName += " (방장)";
                }

                JLabel label;

                // 시간제 턴 또는 개별 권한 규칙에서는
                // 그리기 허용 사용자 그룹의 첫 번째 항목에 제목 표시
                if (isSplitRule()
                        && index == 0
                        && allowedParticipantCount > 0) {

                    label = new JLabel(
                        "<html><b>[그리기 허용]</b><br>"
                        + displayName
                        + "</html>"
                    );

                // 그리기 금지 사용자 그룹의 첫 번째 항목에 제목 표시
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

                // 현재 선택된 항목이면 선택 배경색과 글자색 적용
                if (isSelected) {
                    label.setOpaque(true);
                    label.setBackground(list.getSelectionBackground());
                    label.setForeground(list.getSelectionForeground());
                }

                return label;
            }
        );

        // 참여자 목록에 스크롤 기능 추가
        panel.add(
            new JScrollPane(participantList),
            BorderLayout.CENTER
        );

        // 참여자를 우클릭했을 때 표시할 메뉴 생성
        JPopupMenu popupMenu = new JPopupMenu();

        JMenuItem whisperItem = new JMenuItem("귓속말하기");
        JMenuItem moveToItem = new JMenuItem();
        JMenuItem permissionItem = new JMenuItem();
        JMenuItem transferOwnerItem = new JMenuItem("방장 위임");

        // 그리기 권한 메뉴와 다른 메뉴를 구분하는 구분선
        JSeparator permissionSeparator = new JSeparator();

        popupMenu.add(whisperItem);
        popupMenu.add(moveToItem);
        popupMenu.add(permissionSeparator);
        popupMenu.add(permissionItem);
        popupMenu.add(transferOwnerItem);

        // 귓속말 메뉴 선택 시 해당 사용자에게 귓속말 대상 설정
        whisperItem.addActionListener(e -> {

            String targetName = participantList.getSelectedValue();

            // 대상이 존재하고 본인이 아닌 경우에만 귓속말 설정
            if (targetName != null
                    && !targetName.equalsIgnoreCase(myUserName)) {

                chatPanel.setWhisperTarget(targetName);
            }
        });

        // 커서 이동 메뉴 선택 시 해당 사용자의 커서 위치로 화면 이동
        moveToItem.addActionListener(e -> {

            String targetName = participantList.getSelectedValue();

            if (targetName != null
                    && !targetName.equalsIgnoreCase(myUserName)) {

                canvasPanel.moveToRemoteCursor(targetName);
            }
        });

        // 그리기 권한 변경 메뉴 선택 시 서버에 권한 변경 요청
        permissionItem.addActionListener(e -> {

            String targetName = participantList.getSelectedValue();

            // 대상이 없거나 방장이 아니거나 본인을 선택한 경우 처리하지 않음
            if (targetName == null
                    || !isMyOwner()
                    || targetName.equalsIgnoreCase(myUserName)) {

                return;
            }

            // 현재 대상의 그리기 권한 확인
            boolean currentlyAllowed = isDrawAllowed(targetName);

            // 현재 권한의 반대 값으로 변경 요청
            connection.send(
                Message.setDrawPermission(
                    targetName,
                    !currentlyAllowed
                )
            );
        });

        // 방장 위임 메뉴 선택 시 확인 대화상자 표시
        transferOwnerItem.addActionListener(e -> {

            String targetName = participantList.getSelectedValue();

            // 대상이 없거나 방장이 아니거나 본인을 선택한 경우 처리하지 않음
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

            // 사용자가 확인한 경우 서버에 방장 위임 요청
            if (result == JOptionPane.YES_OPTION) {
                connection.send(Message.transferOwner(targetName));
            }
        });

        // 참여자 목록의 우클릭 이벤트 처리
        participantList.addMouseListener(new MouseAdapter() {

            @Override
            public void mousePressed(MouseEvent e) {
                showPopup(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                showPopup(e);
            }

            /*
             * 우클릭 메뉴 표시.
             * 운영체제에 따라 마우스 누름 또는 놓음 시점에
             * 팝업 이벤트가 발생할 수 있으므로 두 이벤트에서 호출한다.
             */
            private void showPopup(MouseEvent e) {

                // 우클릭 이벤트가 아니면 종료
                if (!e.isPopupTrigger()) {
                    return;
                }

                // 마우스 위치에 해당하는 목록 항목의 인덱스 확인
                int index =
                    participantList.locationToIndex(e.getPoint());

                if (index < 0) {
                    return;
                }

                // 해당 항목의 실제 영역 확인
                Rectangle bounds =
                    participantList.getCellBounds(index, index);

                // 빈 공간을 우클릭한 경우 메뉴를 표시하지 않음
                if (bounds == null || !bounds.contains(e.getPoint())) {
                    return;
                }

                // 우클릭한 항목을 선택 상태로 변경
                String selectedName =
                    participantModel.getElementAt(index);

                participantList.setSelectedIndex(index);

                // 선택한 사용자 이름을 커서 이동 메뉴에 표시
                moveToItem.setText(selectedName + "에게 이동");

                boolean isSelf =
                    selectedName.equalsIgnoreCase(myUserName);

                boolean isOwner = isMyOwner();

                // 본인을 선택한 경우 우클릭 메뉴를 표시하지 않음
                if (isSelf) {
                    return;
                }

                // 방장에게만 방장 위임 메뉴 표시
                transferOwnerItem.setVisible(isOwner);

                // 개별 그리기 권한 규칙이면서 현재 사용자가 방장인 경우
                // 그리기 권한 변경 메뉴 표시
                boolean showPermission =
                    isOwner && isIndividualPermissionRule();

                permissionSeparator.setVisible(showPermission);
                permissionItem.setVisible(showPermission);

                if (showPermission) {

                    // 현재 권한에 따라 메뉴 문구 변경
                    // 허용 상태면 금지 메뉴, 금지 상태면 허용 메뉴 표시
                    permissionItem.setText(
                        isDrawAllowed(selectedName)
                            ? "그리기 금지"
                            : "그리기 허용"
                    );
                }

                // 마우스 위치에 팝업 메뉴 표시
                popupMenu.show(
                    participantList,
                    e.getX(),
                    e.getY()
                );
            }
        });

        return panel;
    }

    /*
     * HTML 문자열에 포함된 특수문자를 HTML 엔티티로 변환.
     * 사용자 이름이 HTML 태그로 해석되는 것을 방지한다.
     */
    private String escapeHtml(String value) {

        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;");
    }

    // 현재 접속한 사용자가 방장인지 확인
    private boolean isMyOwner() {

        return ownerName != null
            && ownerName.equalsIgnoreCase(myUserName);
    }

    // 현재 규칙이 개별 그리기 권한 규칙인지 확인
    private boolean isIndividualPermissionRule() {

        return currentRuleState != null
            && currentRuleState.getRuleConfig()
                instanceof DrawingPermissionConfig;
    }

    // 현재 규칙이 시간제 턴 규칙인지 확인
    private boolean isTimedTurnRule() {

        return currentRuleState != null
            && currentRuleState.getRuleConfig()
                instanceof TimedTurnConfig;
    }

    /*
     * 참여자 목록을 그리기 허용 그룹과 금지 그룹으로 나눠야 하는 규칙인지 확인.
     * 시간제 턴 규칙과 개별 그리기 권한 규칙에서 목록을 분리한다.
     */
    private boolean isSplitRule() {

        return isTimedTurnRule()
            || isIndividualPermissionRule();
    }

    /*
     * 특정 사용자가 현재 그리기 권한을 가지고 있는지 확인.
     * 방장은 항상 허용되며, 개별 권한 규칙에서는
     * 서버가 전달한 허용 사용자 목록을 확인한다.
     */
    private boolean isDrawAllowed(String userName) {

        if (userName == null) {
            return false;
        }

        // 방장은 항상 그리기 허용
        if (userName.equalsIgnoreCase(ownerName)) {
            return true;
        }

        // 규칙 상태가 없으면 기본적으로 허용
        if (currentRuleState == null) {
            return true;
        }

        // 개별 그리기 권한 규칙인 경우 허용 사용자 목록 확인
        if (currentRuleState.getRuleConfig()
                instanceof DrawingPermissionConfig) {

            for (String allowed :
                    currentRuleState.getDrawAllowedUsers()) {

                if (allowed.equalsIgnoreCase(userName)) {
                    return true;
                }
            }

            // 허용 사용자 목록에 없으면 그리기 금지
            return false;
        }

        return false;
    }

    /*
     * 현재 규칙을 기준으로 사용자의 그리기 가능 여부 판단.
     * 시간제 턴 규칙은 현재 턴 사용자만,
     * 개별 권한 규칙은 허용 목록에 포함된 사용자만 그릴 수 있다.
     */
    private boolean canUserDraw(String userName) {

        if (userName == null) {
            return false;
        }

        // 규칙 정보가 없으면 기본적으로 그리기 허용
        if (currentRuleState == null
                || currentRuleState.getRuleConfig() == null) {

            return true;
        }

        // 시간제 턴 규칙: 현재 턴을 가진 사용자만 그리기 가능
        if (isTimedTurnRule()) {

            String currentUser =
                currentRuleState.getCurrentTurnUser();

            return currentUser != null
                && currentUser.equalsIgnoreCase(userName);
        }

        // 개별 권한 규칙: 허용 사용자 목록에 포함되어야 함
        if (isIndividualPermissionRule()) {
            return isDrawAllowed(userName);
        }

        // 그 외 일반 규칙에서는 그리기 허용
        return true;
    }

    /*
     * 현재 규칙에 맞춰 참여자 목록을 다시 구성.
     * 일반 규칙에서는 모든 참여자를 그대로 표시하고,
     * 권한 분리 규칙에서는 허용 그룹을 먼저, 금지 그룹을 나중에 표시한다.
     */
    private void updateParticipantList() {

        // 기존 화면 목록 초기화
        participantModel.clear();

        // 목록을 분리할 필요가 없는 일반 규칙
        if (!isSplitRule()) {

            allowedParticipantCount = 0;

            // 모든 참여자를 순서대로 추가
            for (String name : participantNames) {
                participantModel.addElement(name);
            }

        } else {

            // 그리기 허용 사용자와 금지 사용자를 별도로 분류
            List<String> allowed = new ArrayList<>();
            List<String> denied = new ArrayList<>();

            for (String name : participantNames) {

                if (canUserDraw(name)) {
                    allowed.add(name);
                } else {
                    denied.add(name);
                }
            }

            // 그리기 허용 사용자를 먼저 목록에 추가
            for (String name : allowed) {
                participantModel.addElement(name);
            }

            // 허용 그룹의 마지막 인덱스를 구분하기 위해 인원수 저장
            allowedParticipantCount = allowed.size();

            // 그리기 금지 사용자를 이어서 추가
            for (String name : denied) {
                participantModel.addElement(name);
            }
        }

        // 목록 갱신 후 기존 선택 해제 및 화면 다시 그리기
        participantList.clearSelection();
        participantList.repaint();
    }

    /*
     * 서버에서 전달받은 규칙 상태 반영.
     * 규칙 패널과 참여자 목록을 함께 갱신한다.
     */
    public void setRuleState(RuleState state) {

        currentRuleState = state;
        rulePanel.setRuleState(state);
        updateParticipantList();
    }

    /*
     * 새로운 참여자 추가.
     * 대소문자를 구분하지 않고 중복 여부를 확인한다.
     */
    public void addParticipant(String nickname) {

        boolean exists = participantNames.stream()
            .anyMatch(name -> name.equalsIgnoreCase(nickname));

        if (!exists) {
            participantNames.add(nickname);

            // 참여자 수와 목록 갱신
            updateParticipantCount();
            updateParticipantList();
        }
    }

    /*
     * 참여자 제거.
     * 이름이 일치하는 사용자를 목록에서 삭제하고 화면을 갱신한다.
     */
    public void removeParticipant(String nickname) {

        participantNames.removeIf(
            name -> name.equalsIgnoreCase(nickname)
        );

        updateParticipantCount();
        updateParticipantList();
    }

    // 참여자 수를 제목에 반영하고 화면 갱신
    private void updateParticipantCount() {

        participantBorder.setTitle(
            "참여자 (" + participantNames.size() + ")"
        );

        revalidate();
        repaint();
    }

    // 특정 사용자의 원격 커서 위치를 캔버스에 전달
    public void updateRemoteCursor(
            String userName, int x, int y, String tool) {

        canvasPanel.updateRemoteCursor(userName, x, y, tool);
    }

    // 특정 사용자가 나갔을 때 원격 커서 제거
    public void removeRemoteCursor(String userName) {

        canvasPanel.removeRemoteCursor(userName);
    }

    /*
     * 방장 변경 처리.
     * 현재 방장 이름을 저장하고 방장 여부에 따라 규칙 패널을 갱신한다.
     */
    public void setOwner(String ownerName) {

        this.ownerName = ownerName;
        rulePanel.setOwner(isMyOwner());
        updatePaperButton();

        // 방장이 바뀌면 참여자 목록의 방장 표시와 권한 정보도 갱신
        updateParticipantList();
    }

    // 특정 사용자의 원격 커서 위치로 캔버스 화면 이동
    public void moveToParticipantCursor(String userName) {

        canvasPanel.moveToRemoteCursor(userName);
    }

    // 수신한 채팅 메시지를 채팅 패널에 전달
    public void addChatMessage(
            String userName,
            String text,
            String targetName) {

        chatPanel.addMessage(userName, text, targetName);
    }

    /*
     * 선택한 도구의 옵션 패널 표시.
     * 기존 옵션을 제거한 뒤 새 도구의 옵션 패널을 추가한다.
     */
    private void showOptions(Feature feature) {

        JComponent options = feature.getOptionsPanel();

        optionsArea.removeAll();

        // 옵션 패널이 존재하는 경우에만 추가
        if (options != null) {
            optionsArea.add(options, BorderLayout.CENTER);
        }

        // 옵션 패널이 없으면 옵션 영역 숨김
        optionsArea.setVisible(options != null);

        optionsArea.revalidate();
        optionsArea.repaint();
    }

    /*
     * 상단 도구 모음 생성.
     * 등록된 도구 버튼과 실행 취소, 다시 실행, 처음 위치로 버튼을 배치한다.
     */
    private JToolBar createToolBar(
            FeatureRegistry featureRegistry) {

        JToolBar toolBar = new JToolBar();

        // 도구 모음이 별도 창으로 분리되지 않도록 설정
        toolBar.setFloatable(false);

        // 도구 버튼을 하나의 그룹으로 묶어 하나만 선택되도록 설정
        ButtonGroup toolGroup = new ButtonGroup();

        // 등록된 기능마다 도구 선택 버튼 생성
        for (Feature feature : featureRegistry.getFeatures()) {

            JToggleButton toolButton =
                new JToggleButton(feature.getName());
            ToolIcons.apply(toolButton, ToolIcons.name(feature.getObjectType()));

            // 도구 선택 시 현재 도구 변경 및 해당 도구의 옵션 표시
            toolButton.addActionListener(e -> {
                toolManager.setCurrentTool(feature.createTool());
                canvasPanel.setCursorTool(feature.getObjectType());
                showOptions(feature);
            });

            toolGroup.add(toolButton);
            toolBar.add(toolButton);
        }

        toolBar.addSeparator();

        // 마지막 작업을 취소하는 버튼
        JButton undoButton = new JButton("실행 취소");
        undoButton.addActionListener(e -> historyManager.undo());
        ToolIcons.apply(undoButton, "undo-2");
        toolBar.add(undoButton);

        // 취소한 작업을 다시 실행하는 버튼
        JButton redoButton = new JButton("다시 실행");
        redoButton.addActionListener(e -> historyManager.redo());
        ToolIcons.apply(redoButton, "redo-2");
        toolBar.add(redoButton);

        toolBar.addSeparator();

        // 캔버스 화면을 처음 위치로 되돌리는 버튼
        JButton homeButton = new JButton("처음 위치로");
        homeButton.addActionListener(e -> canvasPanel.resetView());
        ToolIcons.apply(homeButton, "house");
        toolBar.add(homeButton);
        toolBar.addSeparator();
        ToolIcons.apply(paperButton, "layers");
        paperButton.addActionListener(e -> choosePaper());
        updatePaperButton();
        toolBar.add(paperButton);

        return toolBar;
    }
}