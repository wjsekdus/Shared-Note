package common;

import javax.swing.JComponent;

/**
 * 프로그램에 추가되는 하나의 기능(표, 캘린더 등) 단위.
 * FeatureRegistry에 등록하면 상단 도구 버튼으로 나타나고,
 * 버튼을 누르면 createTool()로 만든 도구가 현재 도구가 된다.
 */
public interface Feature {

    /** 기능 이름. 도구 버튼에 표시되며, 등록 시 중복 판단 기준이 된다. */
    String getName();

    /** 이 기능이 사용할 도구를 새로 만들어 반환한다. */
    Tool createTool();

    /** 이 기능이 만드는 객체의 종류 이름(CanvasObject.getType()). 객체를 만들지 않는 기능은 null. */
    String getObjectType();

    /**
     * 서버에서 받은 ID와 데이터(CanvasObject.encode() 결과)로 객체를 다시 만든다.
     * getObjectType()이 null인 기능에서는 호출되지 않는다.
     */
    CanvasObject decodeObject(String id, String data);

    /**
     * 도구 버튼을 눌렀을 때 창 아래쪽에 보여 줄 설정 영역(예: 펜 색상·굵기). 설정이 없는 기능은 null.
     * 버튼을 다시 눌러도 설정이 유지되도록 매번 새로 만들지 말고 같은 패널을 돌려준다.
     */
    default JComponent getOptionsPanel() {
        return null;
    }
}
