package client.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

import client.network.ServerConnection;
import common.DrawingPermissionConfig;
import common.GeneralConfig;
import common.Message;
import common.RuleState;
import common.TimedTurnConfig;

/*
 * 방의 그리기 규칙을 표시하고 변경하는 패널.
 * 방장은 규칙을 선택하고 적용할 수 있으며,
 * 모든 사용자는 현재 규칙과 턴 정보를 확인할 수 있다.
 */
public class RulePanel extends JPanel {

    // 서버와 통신하기 위한 연결 객체
    private final ServerConnection connection;

    // 방장이 적용할 그리기 규칙을 선택하는 콤보박스
    private final JComboBox<String> ruleSelector =
        new JComboBox<>(new String[] {
            "자유 그리기", "시간제한 그리기", "승인된 멤버만 그리기"
        });

    // 선택한 규칙을 서버에 적용하는 버튼
    private final JButton applyButton = new JButton("적용");

    // 현재 적용된 규칙과 진행 상태를 표시하는 라벨
    private final JLabel statusLabel = new JLabel("현재 규칙: 자유 그리기");

    // 규칙 선택 영역의 설명 라벨
    private final JLabel ruleLabel = new JLabel("규칙 선택: ");

    // 현재 접속한 사용자가 방장인지 여부
    private boolean isOwner;

    // 서버에서 전달받은 현재 규칙 상태
    private RuleState currentState;

    // 시간제한 그리기에서 남은 시간을 갱신하는 타이머
    private Timer countdownTimer;

    // 현재 턴의 남은 시간(초)
    private int remainingSeconds;

    /*
     * 규칙 패널 초기화.
     * 규칙 선택 영역과 현재 규칙 표시 영역을 배치하고
     * 적용 버튼에 이벤트 리스너를 등록한다.
     */
    public RulePanel(ServerConnection connection) {

        this.connection = connection;

        setLayout(new BorderLayout(8, 5));
        setBorder(new EmptyBorder(5, 8, 5, 8));

        // 규칙 선택 관련 컴포넌트를 왼쪽부터 배치
        JPanel controlPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));

        controlPanel.add(ruleLabel);
        controlPanel.add(ruleSelector);
        controlPanel.add(applyButton);

        add(controlPanel, BorderLayout.CENTER);

        // 현재 규칙 상태는 패널 위쪽에 표시
        add(statusLabel, BorderLayout.NORTH);

        // 적용 버튼을 누르면 선택한 규칙 적용
        applyButton.addActionListener(e -> applyRule());

        // 현재 방장 여부에 따라 규칙 설정 컴포넌트 표시
        updateControls();
    }

    /*
     * 선택한 그리기 규칙을 서버에 적용 요청.
     * 방장만 규칙을 변경할 수 있다.
     */
    private void applyRule() {

        // 방장이 아니면 규칙 변경 불가
        if (!isOwner) {
            return;
        }

        // 콤보박스에서 선택한 규칙의 인덱스에 따라 처리
        switch (ruleSelector.getSelectedIndex()) {

            case 0: // 자유 그리기: 모든 사용자가 자유롭게 그리기 가능
                connection.send(
                    Message.setRule(new GeneralConfig())
                );
                break;

            case 1: // 시간제한 그리기: 턴 시간과 순서를 추가로 설정
                showTimedTurnDialog();
                break;

            case 2: // 승인된 멤버만 그리기: 허용된 사용자만 그리기 가능
                connection.send(
                    Message.setRule(new DrawingPermissionConfig())
                );
                break;
        }
    }

    /*
     * 시간제한 그리기 설정 창 표시.
     * 턴마다 사용할 시간과 턴 진행 순서를 설정할 수 있다.
     */
    private void showTimedTurnDialog() {

        // 현재 RulePanel이 속한 창을 기준으로 모달 대화상자 생성
        // 모달 창이 열려 있는 동안 다른 창을 조작할 수 없음
        JDialog dialog = new JDialog(
            javax.swing.SwingUtilities.getWindowAncestor(this),
            "시간제한 그리기",
            java.awt.Dialog.ModalityType.APPLICATION_MODAL
        );

        dialog.setLayout(new BorderLayout(10, 10));

        // 턴 시간과 턴 순서를 설정할 영역
        JPanel settingPanel = new JPanel(new GridLayout(2, 2, 8, 8));
        settingPanel.setBorder(new EmptyBorder(15, 15, 10, 15));

        // 턴 시간 설정: 기본값 30초, 최소 1초, 최대 3600초
        // 위아래 버튼으로 1초씩 증감
        JSpinner durationSpinner =
            new JSpinner(new SpinnerNumberModel(30, 1, 3600, 1));

        // 턴 진행 순서 선택: 순차 또는 랜덤
        JComboBox<String> orderSelector =
            new JComboBox<>(new String[] {"순차", "랜덤"});

        settingPanel.add(new JLabel("턴 시간 (초):"));
        settingPanel.add(durationSpinner);
        settingPanel.add(new JLabel("턴 순서:"));
        settingPanel.add(orderSelector);

        // 설정을 적용하거나 취소하는 버튼 영역
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));

        JButton apply = new JButton("적용");
        JButton cancel = new JButton("취소");

        buttonPanel.add(apply);
        buttonPanel.add(cancel);

        // 적용 버튼 클릭 시 설정값을 가져와 서버에 규칙 변경 요청
        apply.addActionListener(e -> {

            // 스피너에서 설정한 턴 시간 가져오기
            int duration = (Integer) durationSpinner.getValue();

            // 선택한 순서에 따라 TurnOrder 값 결정
            TimedTurnConfig.TurnOrder order =
                orderSelector.getSelectedIndex() == 0
                    ? TimedTurnConfig.TurnOrder.SEQUENTIAL
                    : TimedTurnConfig.TurnOrder.RANDOM;

            // 설정한 시간과 순서를 담은 규칙을 서버에 전송
            connection.send(
                Message.setRule(new TimedTurnConfig(duration, order))
            );

            // 설정 적용 후 대화상자 닫기
            dialog.dispose();
        });

        // 취소 버튼 클릭 시 설정을 적용하지 않고 대화상자 닫기
        cancel.addActionListener(e -> dialog.dispose());

        dialog.add(settingPanel, BorderLayout.CENTER);
        dialog.add(buttonPanel, BorderLayout.SOUTH);

        // 컴포넌트 크기에 맞춰 대화상자 크기 조정
        dialog.pack();

        // 대화상자를 현재 RulePanel 중앙에 표시
        dialog.setLocationRelativeTo(this);

        dialog.setVisible(true);
    }

    /*
     * 방장 여부 설정.
     * 방장 여부가 변경되면 규칙 설정 컴포넌트의 표시 상태도 갱신한다.
     */
    public void setOwner(boolean isOwner) {

        this.isOwner = isOwner;
        updateControls();
    }

    /*
     * 방장 여부에 따라 규칙 설정 컴포넌트 표시.
     * 방장에게만 규칙 선택 라벨, 콤보박스, 적용 버튼을 보여준다.
     */
    private void updateControls() {

        ruleLabel.setVisible(isOwner);
        ruleSelector.setVisible(isOwner);
        applyButton.setVisible(isOwner);

        // 컴포넌트 표시 상태 변경에 따른 레이아웃 및 화면 갱신
        revalidate();
        repaint();
    }

    /*
     * 서버에서 전달받은 규칙 상태 반영.
     * 기존 타이머가 있다면 종료하고,
     * 시간제한 규칙인 경우 새로운 카운트다운 타이머를 시작한다.
     */
    public void setRuleState(RuleState state) {

        currentState = state;

        // 기존에 실행 중인 타이머가 있다면 중지
        if (countdownTimer != null) {
            countdownTimer.stop();
            countdownTimer = null;
        }

        // 시간제한 그리기 규칙인지 확인
        if (state != null
                && state.getRuleConfig() instanceof TimedTurnConfig config) {

            // 설정된 턴 시간을 남은 시간으로 초기화
            remainingSeconds = config.getDuration();

            // 1초마다 남은 시간을 감소시키는 타이머 생성
            countdownTimer = new Timer(1000, e -> {

                remainingSeconds--;

                // 남은 시간이 0초 이하가 되면 0으로 고정하고 타이머 중지
                if (remainingSeconds <= 0) {
                    remainingSeconds = 0;
                    countdownTimer.stop();
                }

                // 변경된 남은 시간을 화면에 반영
                updateRuleDisplay();
            });

            // 카운트다운 시작
            countdownTimer.start();
        }

        // 새로운 규칙 상태에 맞춰 표시 내용 갱신
        updateRuleDisplay();
    }

    /*
     * 현재 규칙 상태를 화면에 표시.
     * 규칙 종류에 따라 자유 그리기, 시간제한 그리기,
     * 승인된 멤버만 그리기 상태를 구분해서 보여준다.
     */
    private void updateRuleDisplay() {

        // 규칙이 설정되지 않은 경우 자유 그리기로 표시
        if (currentState == null || !currentState.hasRule()) {
            statusLabel.setText("현재 규칙: 자유 그리기");
            return;
        }

        // 시간제한 그리기 규칙인 경우
        if (currentState.getRuleConfig() instanceof TimedTurnConfig) {

            // 현재 턴을 진행 중인 사용자 이름
            String currentUser = currentState.getCurrentTurnUser();

            // 현재 턴 사용자가 없는 경우
            if (currentUser == null) {
                statusLabel.setText("시간제한 그리기 | 현재 턴: 없음");

            } else {
                // 현재 턴 사용자와 남은 시간 표시
                statusLabel.setText(
                    "시간제한 그리기 | 현재 턴: " + currentUser
                    + " | 남은 시간: " + remainingSeconds + "초"
                );
            }

        // 승인된 멤버만 그리기 규칙인 경우
        } else if (currentState.getRuleConfig()
                instanceof DrawingPermissionConfig) {

            statusLabel.setText("승인된 멤버만 그리기");
        }
    }
}