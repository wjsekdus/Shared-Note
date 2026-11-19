package client.ui;

import java.awt.BorderLayout;

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;

import client.core.FeatureRegistry;
import client.core.HistoryManager;
import client.core.ObjectManager;
import client.core.ToolManager;
import common.Feature;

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

    public MainFrame(FeatureRegistry featureRegistry, ObjectManager objectManager,
                     ToolManager toolManager, HistoryManager historyManager) {
        super("공유 낙서장");
        this.toolManager = toolManager;
        this.historyManager = historyManager;
        this.canvasPanel = new CanvasPanel(objectManager, toolManager);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1200, 800);
        setLocationRelativeTo(null);

        add(createToolBar(featureRegistry), BorderLayout.NORTH);
        add(canvasPanel, BorderLayout.CENTER);
        optionsArea.setVisible(false);
        add(optionsArea, BorderLayout.SOUTH);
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

        return toolBar;
    }
}
