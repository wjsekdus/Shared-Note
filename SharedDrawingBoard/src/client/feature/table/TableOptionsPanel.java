package client.feature.table;

import java.awt.FlowLayout;
import java.util.function.BiConsumer;

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.SpinnerNumberModel;

/**
 * 표를 선택하면 창 아래쪽에 나타나는 설정 영역.
 * 새 표의 행·열 수, 편집 중인 표의 행/열 추가·삭제, 지우개 모드를 고른다.
 */
public class TableOptionsPanel extends JPanel {

    private final JSpinner rowsSpinner = new JSpinner(
            new SpinnerNumberModel(3, TableObject.MIN_COUNT, TableObject.MAX_COUNT, 1));
    private final JSpinner colsSpinner = new JSpinner(
            new SpinnerNumberModel(3, TableObject.MIN_COUNT, TableObject.MAX_COUNT, 1));
    final JToggleButton move = new JToggleButton("이동");
    final JToggleButton format = new JToggleButton("표 서식");
    final JToggleButton cell = new JToggleButton("셀 색상");
    final JToggleButton transform = new JToggleButton("회전");
    private final JToggleButton eraserButton = new JToggleButton("지우개");
    /** 행/열 버튼을 눌렀을 때 실행할 동작. (행이면 true, 추가면 true). 표를 편집 중일 때만 지정된다. */
    private BiConsumer<Boolean, Boolean> onResize;

    public TableOptionsPanel() {
        super(new FlowLayout(FlowLayout.LEFT, 3, 4));
        transform.setToolTipText("객체 가장자리를 잡고 중심 주위로 드래그하세요.");

        add(new JLabel("모드:"));
        JToggleButton editButton = new JToggleButton("편집", true);
        ButtonGroup modeGroup = new ButtonGroup();
        for (JToggleButton button : new JToggleButton[] { editButton, format, cell, move, transform, eraserButton }) {
            modeGroup.add(button);
            add(button);
        }

        add(new JLabel("   새 표 행:"));
        add(rowsSpinner);
        add(new JLabel("열:"));
        add(colsSpinner);

        add(new JLabel("   편집:"));
        addResizeButton("행 추가", true, true);
        addResizeButton("행 삭제", true, false);
        addResizeButton("열 추가", false, true);
        addResizeButton("열 삭제", false, false);
    }

    private void addResizeButton(String label, boolean row, boolean add) {
        JButton button = new JButton(label);
        button.addActionListener(e -> {
            if (onResize != null) {
                onResize.accept(row, add);
            }
        });
        add(button);
    }

    /** 지우개 모드이면 true. 마우스 아래 표만 통째로 지운다. */
    public boolean isEraserMode() {
        return eraserButton.isSelected();
    }

    public int getRows() {
        return (Integer) rowsSpinner.getValue();
    }

    public int getCols() {
        return (Integer) colsSpinner.getValue();
    }

    /** 행/열 추가·삭제 버튼을 눌렀을 때 실행할 동작. 표 도구가 편집을 열고 닫을 때 지정/해제(null)한다. */
    void setOnResize(BiConsumer<Boolean, Boolean> onResize) {
        this.onResize = onResize;
    }
}
