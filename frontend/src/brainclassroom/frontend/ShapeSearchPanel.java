package brainclassroom.frontend;

import brainclassroom.game.ClickFeedback;

import brainclassroom.onboarding.StarterAssessmentService;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.IntConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.ButtonGroup;
import javax.swing.JPanel;

/** 위쪽에 흩어진 도형을 보고 아래의 세 보기 중 같은 도형을 고른다. */
@SuppressWarnings("serial")
public final class ShapeSearchPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final int CHOICE_WIDTH = 190;
    private static final int CHOICE_HEIGHT = 104;
    private static final int CHOICE_GAP = 20;
    private static final int CHOICE_BOTTOM = 18;
    private static final int FIELD_PADDING = 34;
    private static final int FIELD_BOTTOM_GAP = 24;
    private static final Pattern DEGREES = Pattern.compile("(-?\\d+)\\s*(?:도|°)?");
    private static final List<Point2D.Double> SCENE_SLOTS = List.of(
            new Point2D.Double(0.08, 0.15), new Point2D.Double(0.31, 0.09),
            new Point2D.Double(0.55, 0.16), new Point2D.Double(0.82, 0.08),
            new Point2D.Double(0.17, 0.48), new Point2D.Double(0.43, 0.42),
            new Point2D.Double(0.70, 0.49), new Point2D.Double(0.92, 0.39),
            new Point2D.Double(0.07, 0.80), new Point2D.Double(0.34, 0.76),
            new Point2D.Double(0.61, 0.84), new Point2D.Double(0.86, 0.75));

    private final StarterAssessmentService.QuestionView view;
    private final AssessmentTheme theme;
    private final List<ShapeButton> choices = new ArrayList<>();
    private final List<Point2D.Double> positions;

    public ShapeSearchPanel(StarterAssessmentService.QuestionView view, IntConsumer onSelection) {
        this.view = java.util.Objects.requireNonNull(view);
        java.util.Objects.requireNonNull(onSelection);
        if (!view.areaId().equals("attention") || view.sceneItems().isEmpty()
                || view.choices().size() != 3) {
            throw new IllegalArgumentException("위쪽 도형과 선택지 3개가 필요합니다.");
        }
        rejectSizeVariants(view.sceneItems(), view.choices());
        theme = AssessmentTheme.forArea(view.areaId());
        positions = shuffledPositions(view);
        setName("attention-search");
        setOpaque(false);
        setLayout(null);
        setPreferredSize(new Dimension(780, 470));

        ButtonGroup group = new ButtonGroup();
        for (int index = 0; index < view.choices().size(); index++) {
            ShapeButton item = new ShapeButton(index, view.choices().get(index));
            final int selectedIndex = index;
            item.addActionListener(event -> onSelection.accept(selectedIndex));
            group.add(item);
            choices.add(item);
            add(item);
        }
        getAccessibleContext().setAccessibleName("위쪽 그림과 같은 도형 고르기");
        getAccessibleContext().setAccessibleDescription(
                "위쪽 도형 " + view.sceneItems().size() + "개, 선택지 3개");
    }

    @Override
    public void doLayout() {
        int totalWidth = CHOICE_WIDTH * 3 + CHOICE_GAP * 2;
        int startX = (getWidth() - totalWidth) / 2;
        int y = getHeight() - CHOICE_BOTTOM - CHOICE_HEIGHT;
        for (int index = 0; index < choices.size(); index++) {
            choices.get(index).setBounds(startX + index * (CHOICE_WIDTH + CHOICE_GAP),
                    y, CHOICE_WIDTH, CHOICE_HEIGHT);
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = prepare(graphics);
        try {
            int width = getWidth();
            int height = getHeight();
            g.setColor(theme.playfield());
            g.fillRoundRect(4, 4, width - 8, height - 8, 30, 30);

            int choiceTop = height - CHOICE_BOTTOM - CHOICE_HEIGHT;
            int fieldTop = 20;
            int fieldBottom = choiceTop - FIELD_BOTTOM_GAP;
            int fieldWidth = Math.max(1, width - FIELD_PADDING * 2);
            int fieldHeight = Math.max(1, fieldBottom - fieldTop);
            for (int index = 0; index < view.sceneItems().size(); index++) {
                Point2D.Double position = positions.get(index);
                int x = FIELD_PADDING + (int) Math.round(position.x * fieldWidth);
                int y = fieldTop + (int) Math.round(position.y * fieldHeight);
                drawShape(g, x, y, view.sceneItems().get(index), 60);
            }

            g.setColor(new Color(255, 255, 255, 175));
            g.setStroke(new BasicStroke(2));
            g.drawLine(FIELD_PADDING, fieldBottom + 8, width - FIELD_PADDING, fieldBottom + 8);
        } finally {
            g.dispose();
        }
    }

    private static List<Point2D.Double> shuffledPositions(
            StarterAssessmentService.QuestionView view) {
        if (view.sceneItems().size() > SCENE_SLOTS.size()) {
            throw new IllegalArgumentException("위쪽 도형은 최대 " + SCENE_SLOTS.size() + "개까지 표시할 수 있습니다.");
        }
        List<Point2D.Double> shuffled = new ArrayList<>(SCENE_SLOTS);
        long seed = java.util.Objects.hash(view.areaId(), view.difficulty(),
                view.questionNumber(), view.sceneItems());
        Collections.shuffle(shuffled, new Random(seed));
        return List.copyOf(shuffled.subList(0, view.sceneItems().size()));
    }

    private static void rejectSizeVariants(List<String> sceneItems, List<String> choices) {
        Map<String, String> sizes = new HashMap<>();
        List<String> allItems = new ArrayList<>(sceneItems);
        allItems.addAll(choices);
        for (String item : allItems) {
            ShapeSpec spec = ShapeSpec.parse(item);
            String previous = sizes.putIfAbsent(spec.identity(), spec.size());
            if (previous != null && !previous.equals(spec.size())) {
                throw new IllegalArgumentException("같은 색과 모양에 다른 크기를 사용할 수 없습니다: "
                        + spec.identity());
            }
        }
    }

    private static final class ShapeButton extends ClickFeedback.ToggleButton {
        private static final long serialVersionUID = 1L;
        private final String description;

        private ShapeButton(int index, String description) {
            this.description = description;
            setName("attention-item-" + index);
            setText("");
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            setToolTipText(description);
            getAccessibleContext().setAccessibleName((index + 1) + "번 선택지: " + description);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = prepare(graphics);
            try {
                g.setColor(new Color(255, 255, 255, 175));
                g.fillRoundRect(3, 3, getWidth() - 6, getHeight() - 6, 22, 22);
                g.setColor(new Color(177, 187, 177));
                g.setStroke(new BasicStroke(2));
                g.drawRoundRect(4, 4, getWidth() - 8, getHeight() - 8, 22, 22);
                drawShape(g, getWidth() / 2, getHeight() / 2, description, 64);
            } finally {
                g.dispose();
            }
        }
    }

    private static void drawShape(Graphics2D graphics, int centerX, int centerY,
            String description, int maximumSize) {
        ShapeSpec spec = ShapeSpec.parse(description);
        int size = switch (spec.size()) {
            case "large" -> maximumSize;
            case "small" -> maximumSize - 14;
            default -> maximumSize - 7;
        };
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(centerX, centerY);
            g.rotate(Math.toRadians(spec.rotationDegrees()));
            Shape shape = shapeOf(spec.shape(), size);
            Color color = colorOf(spec.color());
            g.setColor(color);
            g.fill(shape);
            g.setColor(color.darker());
            g.setStroke(new BasicStroke(2));
            g.draw(shape);
        } finally {
            g.dispose();
        }
    }

    private static Shape shapeOf(String shapeName, int size) {
        int half = size / 2;
        return switch (shapeName) {
            case "star" -> star(0, 0, half, Math.max(7, size / 5));
            case "square" -> new RoundRectangle2D.Double(-half, -half, size, size,
                    Math.max(8, size / 5.0), Math.max(8, size / 5.0));
            case "triangle" -> AssessmentShapes.equilateralTriangle(size);
            case "diamond" -> new Polygon(new int[] {0, -half, 0, half},
                    new int[] {-half, 0, half, 0}, 4);
            case "pentagon" -> regularPolygon(5, half);
            case "hexagon" -> regularPolygon(6, half);
            case "semicircle" -> new Arc2D.Double(-half, -half, size, size, 0, 180, Arc2D.PIE);
            case "crescent" -> crescent(size);
            default -> new Ellipse2D.Double(-half, -half, size, size);
        };
    }

    private static Shape regularPolygon(int sides, int radius) {
        Polygon polygon = new Polygon();
        for (int index = 0; index < sides; index++) {
            double angle = -Math.PI / 2 + index * Math.PI * 2 / sides;
            polygon.addPoint((int) Math.round(Math.cos(angle) * radius),
                    (int) Math.round(Math.sin(angle) * radius));
        }
        return polygon;
    }

    private static Shape crescent(int size) {
        int half = size / 2;
        Area area = new Area(new Ellipse2D.Double(-half, -half, size, size));
        area.subtract(new Area(new Ellipse2D.Double(-half / 3.0, -half, size, size)));
        return area;
    }

    private static Path2D star(int centerX, int centerY, int outer, int inner) {
        Path2D path = new Path2D.Double();
        for (int point = 0; point < 10; point++) {
            double angle = -Math.PI / 2 + point * Math.PI / 5;
            double radius = point % 2 == 0 ? outer : inner;
            double x = centerX + Math.cos(angle) * radius;
            double y = centerY + Math.sin(angle) * radius;
            if (point == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        path.closePath();
        return path;
    }

    private static Color colorOf(String colorName) {
        return switch (colorName) {
            case "red" -> new Color(226, 82, 75);
            case "orange" -> new Color(236, 137, 46);
            case "yellow" -> new Color(239, 186, 55);
            case "green" -> new Color(35, 120, 70);
            case "teal" -> new Color(36, 153, 151);
            case "mint" -> new Color(168, 230, 207);
            case "blue" -> new Color(64, 137, 201);
            case "navy" -> new Color(54, 70, 139);
            case "sky" -> new Color(97, 185, 224);
            case "purple" -> new Color(139, 92, 190);
            case "pink" -> new Color(225, 91, 151);
            default -> new Color(111, 132, 121);
        };
    }

    private record ShapeSpec(String color, String shape, String size, int rotationDegrees) {
        private static ShapeSpec parse(String description) {
            String text = java.util.Objects.requireNonNull(description).trim();
            String[] parts = text.split("\\|");
            if (parts.length >= 2) {
                String color = normalizeColor(parts[0]);
                String shape = normalizeShape(parts[1]);
                int rotation = parts.length >= 3 ? parseDegrees(parts[2]) : 0;
                String size = parts.length >= 4 ? normalizeSize(parts[3]) : normalizeSize(text);
                return new ShapeSpec(color, shape, size, rotation);
            }
            return new ShapeSpec(normalizeColor(text), normalizeShape(text),
                    normalizeSize(text), parseDegrees(text));
        }

        private String identity() {
            return color + "|" + shape;
        }

        private static String normalizeColor(String text) {
            String lower = text.toLowerCase(Locale.ROOT);
            if (containsAny(lower, "빨", "red")) return "red";
            if (containsAny(lower, "주황", "orange")) return "orange";
            if (containsAny(lower, "노랑", "노란", "yellow")) return "yellow";
            if (containsAny(lower, "청록", "teal")) return "teal";
            if (containsAny(lower, "민트", "mint")) return "mint";
            if (containsAny(lower, "초록", "green")) return "green";
            if (containsAny(lower, "남색", "navy")) return "navy";
            if (containsAny(lower, "하늘", "sky")) return "sky";
            if (containsAny(lower, "파랑", "파란", "blue")) return "blue";
            if (containsAny(lower, "보라", "purple")) return "purple";
            if (containsAny(lower, "분홍", "pink")) return "pink";
            return "neutral";
        }

        private static String normalizeShape(String text) {
            String lower = text.toLowerCase(Locale.ROOT);
            if (containsAny(lower, "초승달", "crescent")) return "crescent";
            if (containsAny(lower, "반원", "semicircle")) return "semicircle";
            if (containsAny(lower, "오각", "pentagon")) return "pentagon";
            if (containsAny(lower, "육각", "hexagon")) return "hexagon";
            if (containsAny(lower, "마름모", "diamond")) return "diamond";
            if (containsAny(lower, "별", "star")) return "star";
            if (containsAny(lower, "네모", "사각", "square")) return "square";
            if (containsAny(lower, "세모", "삼각", "triangle")) return "triangle";
            return "circle";
        }

        private static String normalizeSize(String text) {
            String lower = text.toLowerCase(Locale.ROOT);
            if (containsAny(lower, "큰", "large")) return "large";
            if (containsAny(lower, "작은", "small")) return "small";
            return "medium";
        }

        private static int parseDegrees(String text) {
            Matcher matcher = DEGREES.matcher(text);
            if (!matcher.find()) {
                return 0;
            }
            int degrees = Integer.parseInt(matcher.group(1)) % 360;
            return degrees < 0 ? degrees + 360 : degrees;
        }

        private static boolean containsAny(String text, String... values) {
            for (String value : values) {
                if (text.contains(value)) {
                    return true;
                }
            }
            return false;
        }
    }

    private static Graphics2D prepare(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }
}
