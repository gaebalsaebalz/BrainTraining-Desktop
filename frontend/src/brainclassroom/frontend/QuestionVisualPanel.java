package brainclassroom.frontend;

import brainclassroom.game.GameFonts;

import brainclassroom.game.ClickFeedback;

import brainclassroom.onboarding.StarterAssessmentService;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.JPanel;
import javax.swing.JToggleButton;

/** 문제의 핵심 정보를 글 대신 도형, 색, 위치 관계로 보여 준다. */
@SuppressWarnings("serial")
public final class QuestionVisualPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final Color RED = new Color(222, 76, 65);
    private static final Color ORANGE = new Color(238, 137, 50);
    private static final Color YELLOW = new Color(238, 194, 62);
    private static final Color GREEN = new Color(35, 120, 70);
    private static final Color TEAL = new Color(35, 151, 145);
    private static final Color MINT = new Color(168, 230, 207);
    private static final Color BLUE = new Color(65, 126, 202);
    private static final Color NAVY = new Color(55, 69, 137);
    private static final Color SKY = new Color(91, 180, 224);
    private static final Color PURPLE = new Color(133, 91, 181);
    private static final Color LOGIC_TRAIN_BLACK = new Color(44, 48, 52);
    private static final Color LOGIC_ROBOT_GRAY = new Color(142, 148, 154);
    private static final Pattern NUMBER = Pattern.compile("-?\\d+");

    private final StarterAssessmentService.QuestionView view;
    private final AssessmentTheme theme;

    public QuestionVisualPanel(StarterAssessmentService.QuestionView view) {
        this.view = java.util.Objects.requireNonNull(view);
        theme = AssessmentTheme.forArea(view.areaId());
        setOpaque(false);
        setPreferredSize(new Dimension(780, 260));
        setName(view.phase() == StarterAssessmentService.Phase.MEMORIZE
                ? "memory-stimulus" : "question-visual");
        getAccessibleContext().setAccessibleName(view.prompt());
        getAccessibleContext().setAccessibleDescription(sceneDescription(view));
    }

    public static JToggleButton choiceButton(StarterAssessmentService.QuestionView view, int option) {
        return new VisualChoiceButton(view, option);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = prepare(graphics);
        try {
            int width = getWidth();
            int height = getHeight();
            g.setColor(theme.playfield());
            g.fillRoundRect(8, 8, width - 16, height - 16, 28, 28);
            switch (view.areaId()) {
                case "math" -> drawMathScene(g, width, height);
                case "logic" -> drawLogicScene(g, width, height);
                case "spatial" -> drawSpatialScene(g, width, height);
                case "memory" -> drawMemoryScene(g, width, height);
                case "attention" -> drawAttentionScene(g, width, height);
                case "flexibility" -> drawFlexibilityScene(g, width, height);
                default -> throw new IllegalStateException("알 수 없는 분야: " + view.areaId());
            }
        } finally {
            g.dispose();
        }
    }

    private void drawMathScene(Graphics2D g, int width, int height) {
        ObjectSpec target = objectSpec(view.target());
        drawObjectGroupFitted(g, width / 2, height / 2, target,
                Math.min(width - 90, 470), height - 44, 42, false);
    }

    private void drawLogicScene(Graphics2D g, int width, int height) {
        List<String> rawScales = view.sceneItems();
        if (rawScales.isEmpty()) {
            centered(g, "?", width / 2, height / 2 + 22, 72, new Color(145, 153, 145));
            return;
        }
        int count = rawScales.size();
        int horizontalMargin = 18;
        int verticalMargin = 12;
        int horizontalGap = 8;
        int verticalGap = 8;
        int columns = logicScaleColumns(count);
        int rows = logicScaleRows(count);
        int cellWidth = Math.max(130,
                (width - horizontalMargin * 2 - horizontalGap * (columns - 1)) / columns);
        int cellHeight = Math.max(96,
                (height - verticalMargin * 2 - verticalGap * (rows - 1)) / rows);
        for (int index = 0; index < count; index++) {
            BalanceSpec scale = balanceSpec(rawScales.get(index));
            int row = index / columns;
            int column = index % columns;
            int centerX = horizontalMargin + column * (cellWidth + horizontalGap)
                    + cellWidth / 2;
            int top = verticalMargin + row * (cellHeight + verticalGap);
            drawBalance(g, centerX, top, cellWidth - 10, cellHeight, scale);
        }
    }

    static int logicScaleColumns(int scaleCount) {
        if (scaleCount < 1 || scaleCount > 4) {
            throw new IllegalArgumentException("저울은 1개에서 4개까지 배치할 수 있습니다.");
        }
        return scaleCount == 4 ? 2 : scaleCount;
    }

    static int logicScaleRows(int scaleCount) {
        logicScaleColumns(scaleCount);
        return scaleCount == 4 ? 2 : 1;
    }

    private static void drawBalance(Graphics2D g, int centerX, int top, int availableWidth,
            int availableHeight, BalanceSpec scale) {
        int armHalf = Math.max(48, Math.min(70, availableWidth / 2 - 12));
        int upperInset = Math.max(7, availableHeight / 12);
        int tilt = Math.max(8, Math.min(21, availableHeight / 8));
        int leftArmY = top + upperInset + (scale.leftHeavier() ? tilt : 0);
        int rightArmY = top + upperInset + (scale.leftHeavier() ? 0 : tilt);
        int pivotY = (leftArmY + rightArmY) / 2;
        int panDrop = top + availableHeight * 2 / 3 - pivotY;
        int baseY = top + availableHeight - 7;
        g.setColor(new Color(88, 96, 90));
        g.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(centerX - armHalf, leftArmY, centerX + armHalf, rightArmY);
        g.drawLine(centerX, pivotY, centerX, baseY);
        g.drawLine(centerX - 30, baseY, centerX + 30, baseY);
        drawScalePan(g, centerX - armHalf + 8, leftArmY, leftArmY + panDrop,
                scale.leftItems(), availableWidth);
        drawScalePan(g, centerX + armHalf - 8, rightArmY, rightArmY + panDrop,
                scale.rightItems(), availableWidth);
    }

    private static void drawScalePan(Graphics2D g, int x, int armY, int panY,
            List<String> items, int availableWidth) {
        int halfWidth = Math.max(25, Math.min(38, availableWidth / 5));
        g.setColor(new Color(104, 108, 98));
        g.setStroke(new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(x, armY, x - halfWidth, panY);
        g.drawLine(x, armY, x + halfWidth, panY);
        g.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(x - halfWidth, panY, x + halfWidth, panY);
        g.drawArc(x - halfWidth, panY - 12, halfWidth * 2, 24, 180, 180);
        int itemCount = Math.max(1, items.size());
        int itemSize = itemCount == 1 ? 29 : itemCount == 2 ? 23 : 19;
        int gap = itemSize + 2;
        int startX = x - (itemCount - 1) * gap / 2;
        for (int index = 0; index < items.size(); index++) {
            drawLogicObject(g, startX + index * gap, panY - itemSize / 2 - 5,
                    items.get(index), itemSize);
        }
    }

    private void drawSpatialScene(Graphics2D g, int width, int height) {
        ShapeSpec start = shapeSpec(view.target());
        int turnDegrees = rotationFromPrompt(view.prompt());
        drawShape(g, width / 2 - 170, height / 2, start, 104);
        drawRotationArrow(g, width / 2, height / 2, turnDegrees);
        centered(g, turnDegrees + "°", width / 2, height / 2 + 12, 27, PURPLE);
        g.setColor(new Color(211, 221, 213));
        g.setStroke(new BasicStroke(3));
        g.drawRoundRect(width / 2 + 102, height / 2 - 72, 134, 144, 24, 24);
        centered(g, "?", width / 2 + 169, height / 2 + 24, 70,
                new Color(143, 153, 145));
    }

    private void drawMemoryScene(Graphics2D g, int width, int height) {
        int count = Math.max(1, view.inputLength());
        if (view.phase() == StarterAssessmentService.Phase.MEMORIZE) {
            int tileSize = Math.max(42, Math.min(76, (width - 80) / count - 14));
            drawSequence(g, view.stimulus(), width / 2, height / 2, tileSize);
            return;
        }
        int gap = Math.max(58, Math.min(92, (width - 70) / count));
        int tileSize = Math.max(44, Math.min(66, gap - 14));
        int start = width / 2 - (count - 1) * gap / 2;
        for (int index = 0; index < count; index++) {
            numberTile(g, start + index * gap, height / 2, "?", tileSize,
                    new Color(222, 213, 236));
        }
    }

    private void drawAttentionScene(Graphics2D g, int width, int height) {
        List<String> shapes = view.sceneItems();
        if (shapes.isEmpty()) {
            drawShape(g, width / 2, height / 2, shapeSpec(view.target()), 92);
            return;
        }
        int columns = Math.min(6, Math.max(3, (int) Math.ceil(Math.sqrt(shapes.size() * 2.0))));
        int rows = (shapes.size() + columns - 1) / columns;
        int gapX = Math.min(100, (width - 80) / columns);
        int gapY = Math.min(88, (height - 54) / Math.max(1, rows));
        int startX = width / 2 - (columns - 1) * gapX / 2;
        int startY = height / 2 - (rows - 1) * gapY / 2;
        for (int index = 0; index < shapes.size(); index++) {
            int row = index / columns;
            int column = index % columns;
            int offset = row % 2 == 0 ? 0 : gapX / 5;
            drawShape(g, startX + column * gapX + offset, startY + row * gapY,
                    shapeSpec(shapes.get(index)), Math.min(54, gapY - 10));
        }
    }

    private void drawFlexibilityScene(Graphics2D g, int width, int height) {
        int cardWidth = Math.min(330, width - 70);
        int cardHeight = Math.min(218, height - 28);
        int cardX = width / 2 - cardWidth / 2;
        int cardY = height / 2 - cardHeight / 2;
        g.setColor(new Color(255, 251, 244));
        g.fillRoundRect(cardX, cardY, cardWidth, cardHeight, 34, 34);
        g.setColor(new Color(205, 187, 224));
        g.setStroke(new BasicStroke(4));
        g.drawRoundRect(cardX, cardY, cardWidth, cardHeight, 34, 34);
        centered(g, view.prompt(), width / 2, cardY + 42, 20, Ui.INK);
        drawShape(g, width / 2, cardY + cardHeight / 2 + 35,
                shapeSpec(view.target()), 102);
    }

    private static String sceneDescription(StarterAssessmentService.QuestionView view) {
        return switch (view.areaId()) {
            case "math" -> {
                ObjectSpec spec = objectSpec(view.target());
                yield "목표 물건 " + spec.count() + "개와 네 개의 물건 묶음 선택지";
            }
            case "logic" -> "물체가 1개에서 3개씩 접시 위에 놓인 저울 "
                    + view.sceneItems().size() + "개를 "
                    + (view.sceneItems().size() == 4 ? "2×2로 배치" : "한 줄로 배치");
            case "spatial" -> "기준 " + shapeSpec(view.target()).shape()
                    + "과 " + rotationFromPrompt(view.prompt()) + "도 회전 방향";
            case "memory" -> view.phase() == StarterAssessmentService.Phase.MEMORIZE
                    ? "기억할 순서: " + view.stimulus()
                    : "기억한 숫자 " + view.inputLength() + "개의 입력칸";
            case "attention" -> "문제 영역 위쪽에 흩어진 도형 "
                    + view.sceneItems().size() + "개";
            case "flexibility" -> view.prompt() + " 예시 도형 " + shapeSpec(view.target()).shape();
            default -> view.prompt();
        };
    }

    private static final class VisualChoiceButton extends ClickFeedback.ToggleButton {
        private static final long serialVersionUID = 1L;
        private final StarterAssessmentService.QuestionView view;
        private final int option;

        private VisualChoiceButton(StarterAssessmentService.QuestionView view, int option) {
            this.view = view;
            this.option = option;
            ClickFeedback.setSelectionBorderEnabled(this,
                    view.areaId().equals("math") && view.selectionsRequired() == 2);
            setText("");
            setOpaque(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setPreferredSize(new Dimension(210, view.areaId().equals("math") ? 140 : 135));
            setToolTipText(view.choices().get(option));
            getAccessibleContext().setAccessibleName(
                    (option + 1) + "번 보기: " + accessibleChoice(view, option));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = prepare(graphics);
            try {
                g.setColor(new Color(255, 250, 241));
                g.fillRoundRect(6, 6, getWidth() - 12, getHeight() - 12, 24, 24);
                g.setStroke(new BasicStroke(2));
                g.setColor(new Color(194, 184, 167));
                g.drawRoundRect(7, 7, getWidth() - 14, getHeight() - 14, 24, 24);
                drawChoice(g, view, option, getWidth(), getHeight());
            } finally {
                g.dispose();
            }
        }
    }

    private static String accessibleChoice(StarterAssessmentService.QuestionView view, int option) {
        String raw = view.choices().get(option);
        return switch (view.areaId()) {
            case "math" -> {
                ObjectSpec spec = objectSpec(raw);
                yield spec.color() + " " + spec.object() + " " + spec.count() + "개";
            }
            case "spatial", "flexibility", "attention" -> {
                ShapeSpec spec = shapeSpec(raw);
                yield spec.color() + " " + spec.shape() + " " + spec.rotationDegrees() + "도";
            }
            default -> raw;
        };
    }

    private static void drawChoice(Graphics2D g, StarterAssessmentService.QuestionView view,
            int option, int width, int height) {
        String choice = view.choices().get(option);
        switch (view.areaId()) {
            case "math" -> drawObjectGroupFitted(g, width / 2, height / 2,
                    objectSpec(choice), width - 24, height - 22, 29, true);
            case "logic" -> drawLogicObject(g, width / 2, height / 2, choice,
                    Math.min(82, height - 36));
            case "spatial", "flexibility", "attention" -> drawShape(g, width / 2, height / 2,
                    shapeSpec(choice), Math.min(82, height - 32));
            case "memory" -> drawSequence(g, choice, width / 2, height / 2, 42);
            default -> centered(g, choice, width / 2, height / 2, 22, Ui.INK);
        }
    }

    private static void drawObjectGroupFitted(Graphics2D g, int centerX, int centerY,
            ObjectSpec spec, int availableWidth, int availableHeight, int maximumIconSize, boolean clusterChoices) {
        int count = Math.max(1, spec.count());
        var bounds = MathObjectLayout.objectBounds(spec.object());
        String description = spec.color() + " " + spec.object();
        for (var placement : MathObjectLayout.arrange(count, availableWidth, availableHeight,
                maximumIconSize, spec.object(), clusterChoices)) {
            Graphics2D icon = (Graphics2D) g.create();
            try {
                double scale = placement.width / bounds.width;
                icon.translate(centerX - availableWidth / 2.0 + placement.x - bounds.x * scale,
                        centerY - availableHeight / 2.0 + placement.y - bounds.y * scale);
                icon.scale(scale, scale);
                drawMiniObject(icon, 0, 0, MathObjectLayout.DRAW_SIZE, description);
            } finally { icon.dispose(); }
        }
    }

    private static void drawMiniObject(Graphics2D g, int x, int y, int size,
            String description) {
        drawMiniObject(g, x, y, size, description, namedColor(description));
    }

    private static void drawMiniObject(Graphics2D g, int x, int y, int size,
            String description, Color color) {
        if (description.contains("기차")) {
            g.setColor(color);
            g.fillRoundRect(x - size / 2, y - size / 3, size, size * 2 / 3, 5, 5);
            g.fillRect(x - size / 3, y - size / 2, size * 2 / 3, size / 3);
            g.setColor(new Color(247, 224, 162));
            g.fillRect(x - size / 4, y - size * 2 / 5, size / 5, size / 5);
            g.setColor(Ui.INK);
            g.fillOval(x - size / 3, y + size / 4, Math.max(4, size / 4), Math.max(4, size / 4));
            g.fillOval(x + size / 10, y + size / 4, Math.max(4, size / 4), Math.max(4, size / 4));
        } else if (description.contains("자동차")) {
            drawCar(g, x, y, size, color);
        } else if (description.contains("포도")) {
            int dot = Math.max(5, size / 3);
            g.setColor(color);
            g.fillOval(x - dot, y - dot, dot, dot);
            g.fillOval(x, y - dot, dot, dot);
            g.fillOval(x - dot / 2, y, dot, dot);
            g.setColor(GREEN);
            g.fillOval(x, y - size / 2, dot, Math.max(3, dot / 2));
        } else if (description.contains("로봇")) {
            g.setColor(color);
            g.fillRoundRect(x - size / 3, y - size / 2, size * 2 / 3, size / 2, 4, 4);
            g.fillRoundRect(x - size / 2, y + 1, size, size / 2, 4, 4);
            g.setColor(Color.WHITE);
            g.fillOval(x - size / 6, y - size / 3, Math.max(3, size / 8), Math.max(3, size / 8));
            g.fillOval(x + size / 12, y - size / 3, Math.max(3, size / 8), Math.max(3, size / 8));
        } else if (description.contains("공룡")) {
            g.setColor(color);
            g.fillOval(x - size / 2, y - size / 3, size, size * 2 / 3);
            g.fillOval(x + size / 4, y - size / 2, size / 2, size / 2);
            Polygon tail = new Polygon(new int[] {x - size / 3, x - size, x - size / 2},
                    new int[] {y, y - size / 3, y + size / 4}, 3);
            g.fillPolygon(tail);
        } else if (description.contains("블록")) {
            g.setColor(color);
            g.fillRoundRect(x - size / 2, y - size / 2, size, size, 5, 5);
            g.setColor(color.darker());
            g.setStroke(new BasicStroke(Math.max(1, size / 12)));
            g.drawRoundRect(x - size / 2, y - size / 2, size, size, 5, 5);
        } else if (description.contains("별")) {
            g.setColor(color);
            g.fill(star(x, y, size / 2, Math.max(3, size / 5)));
        } else if (description.contains("사과")) {
            g.setColor(color);
            g.fillOval(x - size / 2, y - size * 2 / 5, size, size * 4 / 5);
            g.setColor(new Color(85, 119, 72));
            g.setStroke(new BasicStroke(Math.max(2, size / 10)));
            g.drawLine(x, y - size / 3, x + size / 8, y - size / 2);
            g.fillOval(x + size / 10, y - size / 2, size / 3, Math.max(3, size / 7));
        } else if (description.contains("공")) {
            g.setColor(color);
            g.fillOval(x - size / 2, y - size / 2, size, size);
            g.setColor(new Color(255, 255, 255, 170));
            g.setStroke(new BasicStroke(Math.max(1, size / 12)));
            g.drawArc(x - size / 3, y - size / 2, size * 2 / 3, size, 80, 200);
        } else {
            drawSheep(g, x, y, size, color);
        }
    }

    private static void drawLogicObject(Graphics2D g, int x, int y, String item, int size) {
        if (item.contains("곰")) {
            drawTeddy(g, x, y, size, new Color(166, 119, 79));
        } else if (item.contains("토끼")) {
            drawRabbit(g, x, y, size, new Color(224, 178, 209));
        } else if (item.contains("새")) {
            drawBird(g, x, y, size, new Color(237, 174, 57));
        } else if (item.contains("자동차")) {
            drawCar(g, x, y, size, namedColor(item));
        } else {
            drawMiniObject(g, x, y, size, item, logicObjectColor(item));
        }
    }

    /** 논리 측정에서 비슷한 윤곽의 물체를 색으로도 구분한다. */
    static Color logicObjectColor(String item) {
        if (item.contains("기차")) {
            return LOGIC_TRAIN_BLACK;
        }
        if (item.contains("로봇")) {
            return LOGIC_ROBOT_GRAY;
        }
        return namedColor(item);
    }

    private static void drawSheep(Graphics2D g, int x, int y, int size, Color color) {
        g.setColor(color);
        g.fillOval(x - size / 2, y - size / 3, size, size * 2 / 3);
        g.fillOval(x + size / 4, y - size / 2, size / 2, size / 2);
        g.setColor(Color.WHITE);
        g.fillOval(x + size / 2, y - size / 3, Math.max(3, size / 7), Math.max(3, size / 7));
        g.setColor(Ui.INK);
        g.fillOval(x + size / 2 + 1, y - size / 3 + 1,
                Math.max(2, size / 14), Math.max(2, size / 14));
    }

    private static void drawTeddy(Graphics2D g, int x, int y, int size, Color color) {
        g.setColor(color);
        g.fillOval(x - size * 2 / 5, y - size / 2, size / 3, size / 3);
        g.fillOval(x + size / 15, y - size / 2, size / 3, size / 3);
        g.fillOval(x - size / 3, y - size * 2 / 5, size * 2 / 3, size * 2 / 3);
        g.fillOval(x - size * 2 / 5, y + size / 8, size * 4 / 5, size / 2);
        g.setColor(new Color(248, 220, 179));
        g.fillOval(x - size / 5, y - size / 10, size * 2 / 5, size / 4);
        face(g, x, y - size / 8, size);
    }

    private static void drawRabbit(Graphics2D g, int x, int y, int size, Color color) {
        g.setColor(color);
        g.fillRoundRect(x - size / 4, y - size * 3 / 4, size / 5, size / 2, size / 5, size / 5);
        g.fillRoundRect(x + size / 20, y - size * 3 / 4, size / 5, size / 2, size / 5, size / 5);
        g.fillOval(x - size / 3, y - size / 2, size * 2 / 3, size * 2 / 3);
        g.fillOval(x - size * 2 / 5, y + size / 8, size * 4 / 5, size / 2);
        face(g, x, y - size / 8, size);
    }

    private static void drawBird(Graphics2D g, int x, int y, int size, Color color) {
        g.setColor(color);
        g.fillOval(x - size / 2, y - size / 3, size, size * 2 / 3);
        g.setColor(color.darker());
        g.fillOval(x - size / 4, y - size / 5, size / 2, size / 2);
        g.setColor(ORANGE);
        Polygon beak = new Polygon(new int[] {x + size / 2, x + size * 3 / 4, x + size / 2},
                new int[] {y - size / 12, y + size / 12, y + size / 5}, 3);
        g.fillPolygon(beak);
        g.setColor(Ui.INK);
        g.fillOval(x + size / 5, y - size / 5, Math.max(3, size / 12), Math.max(3, size / 12));
    }

    private static void face(Graphics2D g, int x, int y, int size) {
        g.setColor(Ui.INK);
        int eye = Math.max(2, size / 16);
        g.fillOval(x - size / 7, y, eye, eye);
        g.fillOval(x + size / 10, y, eye, eye);
        g.fillOval(x - eye / 2, y + size / 8, eye, Math.max(2, eye / 2));
    }

    private static void drawCar(Graphics2D g, int x, int y, int size, Color color) {
        g.setColor(color);
        g.fillRoundRect(x - size / 2, y - size / 5, size, size * 2 / 5, 5, 5);
        g.fillRoundRect(x - size / 4, y - size * 2 / 5, size / 2, size / 3, 5, 5);
        g.setColor(new Color(202, 233, 244));
        g.fillRect(x - size / 6, y - size / 3, size / 3, size / 5);
        g.setColor(Ui.INK);
        int wheel = Math.max(4, size / 5);
        g.fillOval(x - size / 3, y + size / 8, wheel, wheel);
        g.fillOval(x + size / 7, y + size / 8, wheel, wheel);
    }

    private static void drawShape(Graphics2D g, int x, int y, ShapeSpec spec, int size) {
        AffineTransform before = g.getTransform();
        g.translate(x, y);
        g.rotate(Math.toRadians(spec.rotationDegrees()));
        g.setColor(namedColor(spec.color()));
        String shape = spec.shape();
        if (shape.contains("곰")) {
            drawTeddy(g, 0, 0, size, namedColor(spec.color()));
        } else if (shape.contains("집")) {
            drawHouse(g, size);
        } else if (shape.contains("자동차")) {
            drawCar(g, 0, 0, size, namedColor(spec.color()));
        } else if (shape.contains("초승달")) {
            drawCrescent(g, size, namedColor(spec.color()));
        } else if (shape.contains("반원")) {
            g.fill(new Arc2D.Double(-size / 2.0, -size / 2.0, size, size, 0, 180, Arc2D.PIE));
        } else if (shape.contains("별")) {
            g.fill(star(0, 0, size / 2, size / 5));
            g.setColor(new Color(255, 255, 255, 190));
            int markerSize = Math.max(5, size / 7);
            g.fillOval(-size / 14 - markerSize / 2,
                    -size * 3 / 8 - markerSize / 2, markerSize, markerSize);
        } else if (shape.contains("육각")) {
            g.fillPolygon(regularPolygon(0, 0, size / 2, 6, -Math.PI / 2));
        } else if (shape.contains("오각")) {
            g.fillPolygon(regularPolygon(0, 0, size / 2, 5, -Math.PI / 2));
        } else if (shape.contains("사각") || shape.contains("네모")) {
            g.fillRect(-size / 2, -size / 2, size, size);
            g.setColor(new Color(255, 255, 255, 190));
            g.fillOval(-size * 3 / 8, -size * 3 / 8, Math.max(5, size / 7), Math.max(5, size / 7));
        } else if (shape.contains("삼각") || shape.contains("세모")) {
            Polygon triangle = AssessmentShapes.equilateralTriangle(size);
            g.fillPolygon(triangle);
            g.setColor(new Color(255, 255, 255, 190));
            g.fillOval(-size / 10, -size * 3 / 8,
                    Math.max(5, size / 7), Math.max(5, size / 7));
        } else {
            g.fillOval(-size / 2, -size / 2, size, size);
        }
        g.setTransform(before);
    }

    private static void drawHouse(Graphics2D g, int size) {
        Color color = g.getColor();
        g.fillRect(-size / 3, -size / 12, size * 2 / 3, size / 2);
        Polygon roof = new Polygon(new int[] {-size / 2, 0, size / 2},
                new int[] {-size / 12, -size / 2, -size / 12}, 3);
        g.fillPolygon(roof);
        g.setColor(new Color(255, 239, 190));
        g.fillRect(-size / 10, size / 6, size / 5, size / 4);
        g.setColor(color.darker());
        g.fillRect(size / 7, 0, size / 7, size / 7);
    }

    private static void drawCrescent(Graphics2D g, int size, Color color) {
        g.setColor(color);
        Area crescent = new Area(new java.awt.geom.Ellipse2D.Double(
                -size / 2.0, -size / 2.0, size, size));
        crescent.subtract(new Area(new java.awt.geom.Ellipse2D.Double(
                -size / 5.0, -size * 3 / 5.0, size, size)));
        g.fill(crescent);
    }

    private static Polygon regularPolygon(int x, int y, int radius, int sides, double startAngle) {
        Polygon polygon = new Polygon();
        for (int point = 0; point < sides; point++) {
            double angle = startAngle + point * Math.PI * 2 / sides;
            polygon.addPoint(x + (int) Math.round(Math.cos(angle) * radius),
                    y + (int) Math.round(Math.sin(angle) * radius));
        }
        return polygon;
    }

    private static Path2D star(int x, int y, int outer, int inner) {
        Path2D path = new Path2D.Double();
        for (int point = 0; point < 10; point++) {
            double angle = -Math.PI / 2 + point * Math.PI / 5;
            double radius = point % 2 == 0 ? outer : inner;
            double px = x + Math.cos(angle) * radius;
            double py = y + Math.sin(angle) * radius;
            if (point == 0) {
                path.moveTo(px, py);
            } else {
                path.lineTo(px, py);
            }
        }
        path.closePath();
        return path;
    }

    private static void drawRotationArrow(Graphics2D g, int centerX, int centerY, int degrees) {
        int radius = 62;
        double startDegrees = 145;
        double extent = -degrees;
        g.setColor(PURPLE);
        g.setStroke(new BasicStroke(8, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(centerX - radius, centerY - radius, radius * 2, radius * 2,
                startDegrees, extent, Arc2D.OPEN));
        double end = Math.toRadians(startDegrees + extent);
        int endX = (int) Math.round(centerX + radius * Math.cos(end));
        int endY = (int) Math.round(centerY - radius * Math.sin(end));
        double directionX = Math.sin(end);
        double directionY = Math.cos(end);
        double normalX = -directionY;
        double normalY = directionX;
        int length = 23;
        int halfWidth = 13;
        Polygon head = new Polygon();
        head.addPoint(endX, endY);
        head.addPoint((int) Math.round(endX - directionX * length + normalX * halfWidth),
                (int) Math.round(endY - directionY * length + normalY * halfWidth));
        head.addPoint((int) Math.round(endX - directionX * length - normalX * halfWidth),
                (int) Math.round(endY - directionY * length - normalY * halfWidth));
        g.fillPolygon(head);
    }

    private static void drawSequence(Graphics2D g, String sequence, int centerX, int centerY,
            int tileSize) {
        String[] values = sequence.isBlank() ? new String[] {"?"} : sequence.split("\\s*→\\s*");
        int gap = tileSize + 12;
        int start = centerX - (values.length - 1) * gap / 2;
        for (int index = 0; index < values.length; index++) {
            Color fill = index % 2 == 0 ? new Color(218, 232, 247) : new Color(235, 219, 240);
            numberTile(g, start + index * gap, centerY, values[index], tileSize, fill);
            if (index < values.length - 1) {
                centered(g, "›", start + index * gap + gap / 2, centerY + 10,
                        Math.max(18, tileSize / 2), new Color(122, 133, 125));
            }
        }
    }

    private static void numberTile(Graphics2D g, int x, int y, String value, int size, Color fill) {
        g.setColor(fill);
        g.fillRoundRect(x - size / 2, y - size / 2, size, size, 18, 18);
        g.setColor(fill.darker());
        g.setStroke(new BasicStroke(2));
        g.drawRoundRect(x - size / 2, y - size / 2, size, size, 18, 18);
        centered(g, value, x, y + size / 7, Math.max(20, size / 2), Ui.INK);
    }

    private static ObjectSpec objectSpec(String raw) {
        String[] parts = raw.split("\\|", -1);
        if (parts.length == 3) {
            try {
                return new ObjectSpec(parts[0].trim(), parts[1].trim(),
                        Math.max(1, Integer.parseInt(parts[2].trim())));
            } catch (NumberFormatException ignored) {
                // 이전 형식은 아래의 글자 기반 파서로 처리한다.
            }
        }
        Matcher matcher = NUMBER.matcher(raw);
        int count = matcher.find() ? Math.max(1, Integer.parseInt(matcher.group())) : 1;
        return new ObjectSpec(colorName(raw), objectName(raw), count);
    }

    private static ShapeSpec shapeSpec(String raw) {
        String[] parts = raw.split("\\|", -1);
        if (parts.length == 3) {
            try {
                return new ShapeSpec(parts[0].trim(), parts[1].trim(),
                        Integer.parseInt(parts[2].trim()));
            } catch (NumberFormatException ignored) {
                // 이전 형식은 아래의 글자 기반 파서로 처리한다.
            }
        }
        int rotation = 0;
        Matcher matcher = NUMBER.matcher(raw);
        if (matcher.find()) {
            rotation = Integer.parseInt(matcher.group());
        }
        return new ShapeSpec(colorName(raw), shapeName(raw), rotation);
    }

    private static BalanceSpec balanceSpec(String raw) {
        int greater = raw.indexOf('>');
        int less = raw.indexOf('<');
        int separator = greater >= 0 ? greater : less;
        if (separator < 0) {
            throw new IllegalArgumentException("저울 장면 형식을 확인해 주세요: " + raw);
        }
        List<String> first = itemList(raw.substring(0, separator));
        List<String> second = itemList(raw.substring(separator + 1));
        return greater >= 0
                ? new BalanceSpec(first, second, true)
                : new BalanceSpec(first, second, false);
    }

    private static List<String> itemList(String raw) {
        List<String> items = new ArrayList<>();
        for (String item : raw.split(",")) {
            if (!item.isBlank()) {
                items.add(item.trim());
            }
        }
        if (items.isEmpty() || items.size() > 3) {
            throw new IllegalArgumentException("저울 접시에는 물건이 1개에서 3개 필요합니다: " + raw);
        }
        return List.copyOf(items);
    }

    private static int rotationFromPrompt(String prompt) {
        Matcher matcher = NUMBER.matcher(prompt);
        if (matcher.find()) {
            int value = Math.abs(Integer.parseInt(matcher.group()));
            if (value == 90 || value == 180 || value == 270) {
                return value;
            }
        }
        return 90;
    }

    private static String objectName(String raw) {
        for (String object : List.of("기차", "자동차", "로봇", "포도", "공룡", "블록", "사과", "별", "공", "양")) {
            if (raw.contains(object)) {
                return object;
            }
        }
        return "양";
    }

    private static String shapeName(String raw) {
        for (String shape : List.of("곰인형", "자동차", "초승달", "반원", "육각형", "오각형",
                "사각형", "정삼각형", "삼각형", "별", "집", "원", "네모", "세모")) {
            if (raw.contains(shape)) {
                return shape;
            }
        }
        if (raw.contains("★")) {
            return "별";
        }
        if (raw.contains("■")) {
            return "사각형";
        }
        if (raw.contains("▲") || raw.contains("▶") || raw.contains("▼") || raw.contains("◀")) {
            return "삼각형";
        }
        return "원";
    }

    private static String colorName(String raw) {
        for (String color : List.of("빨강", "빨간", "주황", "노랑", "노란", "초록", "청록", "민트",
                "파랑", "파란", "남색", "하늘", "보라", "분홍")) {
            if (raw.contains(color)) {
                return color;
            }
        }
        return "보라";
    }

    private static Color namedColor(String description) {
        if (description.contains("하늘")) {
            return SKY;
        }
        if (description.contains("남색")) {
            return NAVY;
        }
        if (description.contains("청록")) {
            return TEAL;
        }
        if (description.contains("민트")) {
            return MINT;
        }
        if (description.contains("빨")) {
            return RED;
        }
        if (description.contains("주황")) {
            return ORANGE;
        }
        if (description.contains("노랑") || description.contains("노란")) {
            return YELLOW;
        }
        if (description.contains("초록")) {
            return GREEN;
        }
        if (description.contains("파랑") || description.contains("파란")) {
            return BLUE;
        }
        if (description.contains("분홍")) {
            return new Color(225, 87, 148);
        }
        return PURPLE;
    }

    private static void centered(Graphics2D g, String text, int x, int baseline,
            int size, Color color) {
        g.setFont(GameFonts.at(size));
        g.setColor(color);
        int textWidth = g.getFontMetrics().stringWidth(text);
        g.drawString(text, x - textWidth / 2, baseline);
    }

    private static Graphics2D prepare(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }

    private record ObjectSpec(String color, String object, int count) {
    }

    private record ShapeSpec(String color, String shape, int rotationDegrees) {
    }

    private record BalanceSpec(List<String> leftItems, List<String> rightItems,
            boolean leftHeavier) {
    }
}
