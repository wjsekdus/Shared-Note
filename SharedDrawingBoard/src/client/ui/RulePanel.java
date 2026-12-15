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

public class RulePanel extends JPanel {
    private final ServerConnection connection;

    private final JComboBox<String> ruleSelector =
    	    new JComboBox<>(new String[] {
    	        "자유 그리기", "시간제한 그리기", "승인된 멤버만 그리기"
    	    });

    private final JButton applyButton = new JButton("적용");
    private final JLabel statusLabel = new JLabel("현재 규칙: 자유 그리기");
    private final JLabel ruleLabel = new JLabel("규칙 선택: ");
    private boolean isOwner;
    
    private RuleState currentState;
    private Timer countdownTimer;
    private int remainingSeconds;

    public RulePanel(ServerConnection connection) {
        this.connection = connection;

        setLayout(new BorderLayout(8, 5));
        setBorder(new EmptyBorder(5, 8, 5, 8));

        JPanel controlPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));

        controlPanel.add(ruleLabel);
        controlPanel.add(ruleSelector);
        controlPanel.add(applyButton);

        add(controlPanel, BorderLayout.CENTER);
        add(statusLabel, BorderLayout.NORTH);
        applyButton.addActionListener(e -> applyRule());

        updateControls();
    }

    private void applyRule() {
        if (!isOwner) {
            return;
        }

        switch (ruleSelector.getSelectedIndex()) {
            case 0: // 자유 그리기
                connection.send(
                    Message.setRule(new GeneralConfig())
                );
                break;

            case 1: // 시간제한 그리기
                showTimedTurnDialog();
                break;

            case 2: // 승인된 멤버만 그리기
                connection.send(
                    Message.setRule(new DrawingPermissionConfig())
                );
                break;
        }
    }

    // 시간제한 설정 창
    private void showTimedTurnDialog() {

        JDialog dialog = new JDialog(
            javax.swing.SwingUtilities.getWindowAncestor(this),
            "시간제한 그리기",
            java.awt.Dialog.ModalityType.APPLICATION_MODAL
        );

        dialog.setLayout(new BorderLayout(10, 10));

        JPanel settingPanel = new JPanel(new GridLayout(2, 2, 8, 8));
        settingPanel.setBorder(new EmptyBorder(15, 15, 10, 15));

        JSpinner durationSpinner =
            new JSpinner(new SpinnerNumberModel(30, 1, 3600, 1));

        JComboBox<String> orderSelector =
            new JComboBox<>(new String[] {"순차", "랜덤"});

        settingPanel.add(new JLabel("턴 시간 (초):"));
        settingPanel.add(durationSpinner);

        settingPanel.add(new JLabel("턴 순서:"));
        settingPanel.add(orderSelector);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));

        JButton apply = new JButton("적용");
        JButton cancel = new JButton("취소");

        buttonPanel.add(apply);
        buttonPanel.add(cancel);

        apply.addActionListener(e -> {

            int duration = (Integer) durationSpinner.getValue();

            TimedTurnConfig.TurnOrder order =
                orderSelector.getSelectedIndex() == 0
                    ? TimedTurnConfig.TurnOrder.SEQUENTIAL
                    : TimedTurnConfig.TurnOrder.RANDOM;

            connection.send(
                Message.setRule(new TimedTurnConfig(duration, order))
            );

            dialog.dispose();
        });

        cancel.addActionListener(e -> dialog.dispose());

        dialog.add(settingPanel, BorderLayout.CENTER);
        dialog.add(buttonPanel, BorderLayout.SOUTH);

        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    public void setOwner(boolean isOwner) {
        this.isOwner = isOwner;
        updateControls();
    }

    private void updateControls() {
        ruleLabel.setVisible(isOwner);
        ruleSelector.setVisible(isOwner);
        applyButton.setVisible(isOwner);

        revalidate();
        repaint();
    }

    public void setRuleState(RuleState state) {

        currentState = state;

        if (countdownTimer != null) {
            countdownTimer.stop();
            countdownTimer = null;
        }

        if (state != null
                && state.getRuleConfig() instanceof TimedTurnConfig config) {

            remainingSeconds = config.getDuration();

            countdownTimer = new Timer(1000, e -> {
                remainingSeconds--;

                if (remainingSeconds <= 0) {
                    remainingSeconds = 0;
                    countdownTimer.stop();
                }

                updateRuleDisplay();
            });

            countdownTimer.start();
        }

        updateRuleDisplay();
    }

    private void updateRuleDisplay() {
        if (currentState == null || !currentState.hasRule()) {
            statusLabel.setText("현재 규칙: 자유 그리기");
            return;
        }

        if (currentState.getRuleConfig() instanceof TimedTurnConfig) {

            String currentUser = currentState.getCurrentTurnUser();

            if (currentUser == null) {
                statusLabel.setText("시간제한 그리기 | 현재 턴: 없음");
            } else {
                statusLabel.setText(
                    "시간제한 그리기 | 현재 턴: " + currentUser
                    + " | 남은 시간: " + remainingSeconds + "초"
                );
            }

        } else if (currentState.getRuleConfig()
                instanceof DrawingPermissionConfig) {
            statusLabel.setText("승인된 멤버만 그리기");
        }
    }
}
