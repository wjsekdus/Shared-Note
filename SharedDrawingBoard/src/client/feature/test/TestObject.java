package client.feature.test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.UUID;

import common.CanvasObject;

/**
 * 아키텍처 검증용 사각형 객체. 화면에 ID 앞 8자리를 표시해 객체 구분과 ID 유지 여부를 눈으로 확인할 수 있다.
 */
public class TestObject implements CanvasObject {

    /** 객체 종류 이름. TestFeature.getObjectType()도 이 값을 쓴다. */
    public static final String TYPE = "test";

    private final String id;
    private int x;
    private int y;
    private final int width;
    private final int height;

    /** 새 객체를 만든다. ID는 여기서 한 번 정해진다. */
    public TestObject(int x, int y, int width, int height) {
        this(UUID.randomUUID().toString(), x, y, width, height);
    }

    /** 서버에서 받은 ID로 같은 객체를 다시 만든다. */
    TestObject(String id, int x, int y, int width, int height) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    /** encode() 결과("x,y,width,height")와 ID로 객체를 다시 만든다. */
    static TestObject decode(String id, String data) {
        String[] parts = data.split(",");
        return new TestObject(id, Integer.parseInt(parts[0]), Integer.parseInt(parts[1]),
                Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public String encode() {
        return x + "," + y + "," + width + "," + height;
    }

    @Override
    public void draw(Graphics2D g) {
        g.setColor(new Color(180, 210, 255));
        g.fillRect(x, y, width, height);
        g.setColor(Color.BLUE);
        g.drawRect(x, y, width, height);
        g.setColor(Color.BLACK);
        g.drawString(id.substring(0, 8), x + 5, y + 15);
    }

    @Override
    public void move(int dx, int dy) {
        x += dx;
        y += dy;
    }

    @Override
    public boolean contains(int px, int py) {
        return px >= x && px < x + width && py >= y && py < y + height;
    }
}
