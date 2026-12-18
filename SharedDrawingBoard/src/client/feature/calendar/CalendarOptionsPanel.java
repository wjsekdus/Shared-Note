package client.feature.calendar;

import java.awt.FlowLayout;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Locale;

import javax.swing.ButtonGroup;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;

import com.github.lgooddatepicker.components.DatePicker;
import com.github.lgooddatepicker.components.DatePickerSettings;

/**
 * 캘린더를 선택하면 창 아래쪽에 나타나는 설정 영역.
 * 새 달력이 보여 줄 달(날짜 선택기로 고른 날짜의 달)과 지우개 모드를 고른다.
 */
public class CalendarOptionsPanel extends JPanel {

    private final DatePicker monthPicker;
    final JToggleButton move = new JToggleButton("이동");
    final JToggleButton transform = new JToggleButton("회전");
    private final JToggleButton eraserButton = new JToggleButton("지우개");

    public CalendarOptionsPanel() {
        super(new FlowLayout(FlowLayout.LEFT));
        transform.setToolTipText("객체 가장자리를 잡고 중심 주위로 드래그하세요.");

        DatePickerSettings settings = new DatePickerSettings(Locale.KOREAN);
        settings.setAllowEmptyDates(false);
        monthPicker = new DatePicker(settings);
        monthPicker.setDate(LocalDate.now());

        add(new JLabel("모드:"));
        JToggleButton insertButton = new JToggleButton("삽입", true);
        ButtonGroup modeGroup = new ButtonGroup();
        for (JToggleButton button : new JToggleButton[] { insertButton, move, transform, eraserButton }) {
            modeGroup.add(button);
            add(button);
        }
        add(new JLabel("   새 달력의 달:"));
        add(monthPicker);
    }

    /** 지우개 모드이면 true. 마우스 아래 달력만 통째로 지운다. */
    public boolean isEraserMode() {
        return eraserButton.isSelected();
    }

    /** 새 달력이 보여 줄 달. */
    public YearMonth getYearMonth() {
        LocalDate date = monthPicker.getDate();
        return YearMonth.from(date != null ? date : LocalDate.now());
    }
}
