package client.feature.text;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.font.FontRenderContext;
import java.awt.geom.Rectangle2D;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import common.CanvasObject;

/**
 * 캔버스 위의 글자 한 줄. 왼쪽 위 위치, 글자, 색, 글자 크기를 가진다.
 */
public class TextObject implements CanvasObject {

    /** 객체 종류 이름. TextFeature.getObjectType()도 이 값을 쓴다. */
    public static final String TYPE = "text";

    /** 글자 영역을 계산할 때 쓰는 기준. 화면 없이도 같은 크기를 얻기 위해 고정값을 쓴다. */
    private static final FontRenderContext FRC = new FontRenderContext(null, true, true);

    private final String id;
    private int x;
    private int y;
    private final String text;
    private final Color color;
    private final int size;
    /** Font.PLAIN / Font.BOLD / Font.ITALIC 조합. */
    private final int style;

    /** 새 텍스트를 만든다. ID는 여기서 한 번 정해진다. color 의 알파 값이 투명도다. */
    public TextObject(int x, int y, String text, Color color, int size, int style) {
        this(UUID.randomUUID().toString(), x, y, text, color, size, style);
    }

    /** 서버에서 받은 ID로 같은 텍스트를 다시 만든다. 수정할 때도 원래 ID를 그대로 쓴다. */
    TextObject(String id, int x, int y, String text, Color color, int size, int style) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.text = text;
        this.color = color;
        this.size = size;
        this.style = style;
    }

    /** encode() 결과("색ARGB,크기,글꼴스타일,x,y,Base64글자")와 ID로 텍스트를 다시 만든다. */
    static TextObject decode(String id, String data) {
        String[] parts = data.split(",",-1);
        // 두 번째 인자 true: 투명도(알파)까지 함께 읽는다.
        Color color = new Color(Integer.parseInt(parts[0]), true);
        int size = Integer.parseInt(parts[1]);
        int style = Integer.parseInt(parts[2]);
        int x = Integer.parseInt(parts[3]);
        int y = Integer.parseInt(parts[4]);
        String text = new String(Base64.getDecoder().decode(parts[5]), StandardCharsets.UTF_8);
        return new TextObject(id, x, y, text, color, size, style);
    }

    /** 글자 크기·스타일에 맞는 글꼴. 입력칸도 같은 글꼴을 써서 입력 중 모습과 확정 후 모습을 맞춘다. */
    static Font fontOf(int size, int style) {
        return new Font(Font.DIALOG, style, size);
    }

    /** 같은 ID·위치를 유지하고 글자와 서식만 바꾼 텍스트. 수정 작업에 쓴다. */
    TextObject withContent(String newText, Color newColor, int newSize, int newStyle) {
        return new TextObject(id, x, y, newText, newColor, newSize, newStyle);
    }

    int getX() {
        return x;
    }

    int getY() {
        return y;
    }

    String getText() {
        return text;
    }

    Color getColor() {
        return color;
    }

    int getSize() {
        return size;
    }

    int getStyle() {
        return style;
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
        // 사용자가 입력한 글자에는 쉼표가 들어갈 수 있으므로 Base64(쉼표 없음)로 바꿔 넣는다.
        String encodedText = Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
        return color.getRGB() + "," + size + "," + style + "," + x + "," + y + "," + encodedText;
    }

    @Override
    public void draw(Graphics2D g) {
        Font font = fontOf(size, style);
        g.setFont(font);
        g.setColor(color);
        g.drawString(text, x, y + g.getFontMetrics(font).getAscent());
    }

    @Override
    public void move(int dx, int dy) {
        x += dx;
        y += dy;
    }

    @Override
    public boolean contains(int px, int py) {
        Font font = fontOf(size, style);
        Rectangle2D bounds = font.getStringBounds(text, FRC);
        double height = font.getLineMetrics(text, FRC).getHeight();
        return px >= x && px <= x + bounds.getWidth() && py >= y && py <= y + height;
    }
}
