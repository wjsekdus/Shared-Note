package client.feature.drawing;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import client.core.AddObjectCommand;
import client.core.HistoryManager;
import client.core.ObjectManager;
import client.core.RemoveObjectCommand;
import common.CanvasObject;
import common.Tool;

/**
 * 그리기/형광펜/분무기 모드: 누른 순간부터 뗄 때까지의 마우스 경로를 객체 하나로 만든다.
 * 직선/사각형/원/삼각형 모드: 누른 점과 현재 점 두 개로 도형을 만든다.
 * 드래그 중 점은 이 도구 안에만 모아 미리보기로 그리고, 놓는 순간 AddObjectCommand 하나로 서버에 보낸다.
 * 지우개 모드: 마우스가 지나가는 자리의 펜 선(StrokeObject)만 RemoveObjectCommand로 통째로 지운다.
 * 모드는 누르는 순간 설정 영역에서 읽는다.
 */
public class PenTool implements Tool {

    private final HistoryManager historyManager;
    private final ObjectManager objectManager;
    private final PenOptionsPanel options;
    /** 그리는 중인 선의 색과 굵기. 그리는 도중 설정을 바꿔도 이 선은 바뀌지 않도록 누를 때 정한다. */
    private Color color;
    private int width;
    /** 그리는 중인 모드와 분무기 점 배치 값. 누를 때 정한다. */
    private PenMode mode;
    private long seed;

    /** 지우개로 누르고 있는 중이면 true. */
    private boolean erasing;
    /** 이번 드래그에서 이미 삭제를 요청한 객체 ID. 서버 답장 전까지 목록에 남아 있어 중복 요청을 막는다. */
    private final Set<String> erasedIds = new HashSet<>();

    /** 그리는 중인 점. 도형 모드에서는 [0]=누른 점, [1]=현재 점. 그리지 않을 때는 count가 0이다. */
    private int[] xs = new int[64];
    private int[] ys = new int[64];
    private int count;

    public PenTool(HistoryManager historyManager, ObjectManager objectManager, PenOptionsPanel options) {
        this.historyManager = historyManager;
        this.objectManager = objectManager;
        this.options = options;
    }

    @Override
    public void mousePressed(MouseEvent e) {
        mode = options.getMode();
        erasing = mode == PenMode.ERASER;
        if (erasing) {
            erasedIds.clear();
            eraseAt(e.getX(), e.getY());
            return;
        }
        if (mode == PenMode.HIGHLIGHTER) {
            color = StrokeObject.highlighterColor(options.getColor());
            width = options.getStrokeWidth() * StrokeObject.HIGHLIGHTER_WIDTH_SCALE;
        } else {
            color = options.getColor();
            width = options.getStrokeWidth();
        }
        seed = ThreadLocalRandom.current().nextLong();
        count = 0;
        addPoint(e.getX(), e.getY());
        if (mode.isShape()) {
            // 두 번째 점은 드래그하는 동안 현재 마우스 위치로 계속 바뀐다.
            addPoint(e.getX(), e.getY());
        }
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (erasing) {
            eraseAt(e.getX(), e.getY());
            return;
        }
        if (count == 0) {
            return;
        }
        if (mode.isShape()) {
            xs[1] = e.getX();
            ys[1] = e.getY();
            return;
        }
        // 같은 자리에 머무는 동안 생기는 중복 점은 저장하지 않는다.
        if (xs[count - 1] != e.getX() || ys[count - 1] != e.getY()) {
            addPoint(e.getX(), e.getY());
        }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (erasing) {
            erasing = false;
            return;
        }
        if (count == 0) {
            return;
        }
        // 클릭만 한 도형(크기 0)은 보이지 않으므로 만들지 않는다.
        if (mode.isShape() && xs[0] == xs[1] && ys[0] == ys[1]) {
            count = 0;
            return;
        }
        StrokeObject stroke = 
        		new StrokeObject(mode, Arrays.copyOf(xs, count), Arrays.copyOf(ys, count), color, width, seed);
        count = 0;
        historyManager.executeCommand(new AddObjectCommand(stroke));
    }

    @Override
    public void drawPreview(Graphics2D g) {
        if (count > 0) {
            StrokeObject.drawStroke(g, mode, xs, ys, count, color, width, seed);
        }
    }

    /**
     * (x, y)에서 맨 위에 그려진 펜 선 하나만 지운다. 텍스트·표 같은 다른 종류의 객체는 건너뛰고
     * 지우지 않는다 (각 기능의 지우개가 자기 객체만 지운다).
     * 맨 위 선이 이미 삭제 요청한 선이라면, 서버 반영 전에 그 아래 선까지
     * 지워지지 않도록 아무것도 하지 않는다.
     */
    private void eraseAt(int x, int y) {
        List<CanvasObject> objects = objectManager.getObjects();
        for (int i = objects.size() - 1; i >= 0; i--) {
            CanvasObject object = objects.get(i);
            if (object instanceof StrokeObject && object.contains(x, y)) {
                if (erasedIds.add(object.getId())) {
                    historyManager.executeCommand(new RemoveObjectCommand(object));
                }
                return;
            }
        }
    }

    private void addPoint(int x, int y) {
        if (count == xs.length) {
            xs = Arrays.copyOf(xs, count * 2);
            ys = Arrays.copyOf(ys, count * 2);
        }
        xs[count] = x;
        ys[count] = y;
        count++;
    }
}
