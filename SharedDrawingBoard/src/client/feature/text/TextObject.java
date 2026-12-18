package client.feature.text;

import client.feature.support.Transform;
import javax.swing.text.*;
import java.awt.font.*;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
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
        TextObject result = new TextObject(id, x, y, text, color, size, style);
        if (parts.length == 9) {
            result.transform = new Transform(Integer.parseInt(parts[6]), Integer.parseInt(parts[7]));
            result.runs = parts[8];
            result.visit((start, end, ink, pt, flags) -> {
                if (start >= end || end > text.length() || pt < 1 || pt > 72 || flags < 0 || flags > 3)
                    throw new IllegalArgumentException("텍스트 서식 범위 초과");
            });
        }
        return result;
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
        return color.getRGB() + "," + size + "," + style + "," + x + "," + y + "," + encodedText + "," + transform.angle() + "," + transform.percent() + "," + runs;
    }

    Transform transform = Transform.IDENTITY;
    private String runs = "";

    TextObject transformed(Transform next) {
        TextObject copy = withContent(text, color, size, style);
        copy.transform = next;
        copy.runs = runs;
        return copy;
    }

    static SimpleAttributeSet attributes(Color color, int size, int style) {
        var attrs = new SimpleAttributeSet();
        StyleConstants.setFontFamily(attrs, Font.DIALOG);
        StyleConstants.setFontSize(attrs, size);
        StyleConstants.setBold(attrs, (style & Font.BOLD) != 0);
        StyleConstants.setItalic(attrs, (style & Font.ITALIC) != 0);
        StyleConstants.setForeground(attrs, color);
        return attrs;
    }

    // 각 구간의 끝 위치와 서식만 전송한다. Swing 문서는 로컬 편집에만 쓴다.
    TextObject capture(StyledDocument doc, Transform next) {
        transform = next;
        StringBuilder data = new StringBuilder();
        for (int start = 0; start < doc.getLength();) {
            Element element = doc.getCharacterElement(start);
            AttributeSet a = element.getAttributes();
            start = Math.min(doc.getLength(), element.getEndOffset());
            int flags = (StyleConstants.isBold(a) ? Font.BOLD : 0) | (StyleConstants.isItalic(a) ? Font.ITALIC : 0);
            data.append(start).append(':').append(StyleConstants.getForeground(a).getRGB())
                    .append(':').append(StyleConstants.getFontSize(a)).append(':').append(flags).append(';');
        }
        runs = data.toString();
        return this;
    }

    void restore(StyledDocument doc) {
        visit((start, end, ink, pt, flags) ->
                doc.setCharacterAttributes(start, end - start, attributes(ink, pt, flags), true));
    }

    private interface Visitor {
        void apply(int start, int end, Color ink, int pt, int flags);
    }

    private void visit(Visitor visitor) {
        if (runs.isEmpty()) {
            visitor.apply(0, text.length(), color, size, style);
            return;
        }
        int start = 0;
        for (String run : runs.split(";")) {
            String[] p = run.split(":");
            int end = Integer.parseInt(p[0]);
            visitor.apply(start, end, new Color(Integer.parseInt(p[1]), true),
                    Integer.parseInt(p[2]), Integer.parseInt(p[3]));
            start = end;
        }
    }

    private TextLayout layout() {
        var value = new java.text.AttributedString(text);
        visit((start, end, ink, pt, flags) -> {
            value.addAttribute(TextAttribute.FONT, fontOf(pt, flags), start, end);
            value.addAttribute(TextAttribute.FOREGROUND, ink, start, end);
        });
        return new TextLayout(value.getIterator(), FRC);
    }

    @Override
    public void draw(Graphics2D source) {
        if (text.isEmpty()) return;
        Graphics2D g = (Graphics2D) source.create();
        g.transform(transform.matrix(x, y));
        TextLayout line = layout();
        line.draw(g, x, y + line.getAscent());
        g.dispose();
    }

    @Override
    public void move(int dx, int dy) {
        x += dx;
        y += dy;
    }

    @Override
    public boolean contains(int px, int py) {
        if (text.isEmpty()) return false;
        var point = transform.local(x, y, px, py);
        TextLayout line = layout();
        return point.x >= x && point.x <= x + line.getAdvance() && point.y >= y
                && point.y <= y + line.getAscent() + line.getDescent();
    }

    java.awt.geom.Point2D center() {
        TextLayout line = layout();
        return transform.center(x, y, line.getAdvance(), line.getAscent() + line.getDescent());
    }

    TextObject turned(int delta) {
        var copy = transformed(transform.turned(delta));
        Transform.align(copy, center(), copy.center());
        return copy;
    }
}
