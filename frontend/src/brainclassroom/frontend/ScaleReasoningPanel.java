package brainclassroom.frontend;

import brainclassroom.game.GameFonts;

import brainclassroom.game.ClickFeedback;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.List;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;

/** 저울 추리 측정 화면. 전달받은 기울기와 도형을 그리고 보기 선택만 처리한다. */
public final class ScaleReasoningPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final Border OPTION_BORDER = BorderFactory.createLineBorder(FrontendUi.DARK_LINE, 2);

    public enum Side {
        LEFT_DOWN, LEVEL, RIGHT_DOWN
    }

    public enum Piece implements Icon {
        BALL("A", "공", 0x51DDC9),
        TRIANGLE("B", "삼각형", 0xFFD276),
        BLOCK("C", "블록", 0xFF897F),
        STAR("D", "별", 0xF5F2E6);

        private static final Path2D STAR_SHAPE = createStarShape();

        private final String letter;
        private final String name;
        private final Color color;

        Piece(String letter, String name, int rgb) {
            this.letter = letter;
            this.name = name;
            this.color = new Color(rgb);
        }

        @Override
        public int getIconWidth() {
            return 28;
        }

        @Override
        public int getIconHeight() {
            return 28;
        }

        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.translate(x, y);
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setPaint(new GradientPaint(5, 2, color.brighter(), 22, 28, color.darker()));
                switch (this) {
                    case BALL -> g.fillOval(1, 1, 26, 26);
                    case TRIANGLE -> g.fillPolygon(new int[]{14, 28, 0}, new int[]{0, 27, 27}, 3);
                    case BLOCK -> g.fillRoundRect(1, 1, 26, 26, 5, 5);
                    case STAR -> g.fill(STAR_SHAPE);
                }
            } finally {
                g.dispose();
            }
        }

        private static Path2D createStarShape() {
            Path2D star = new Path2D.Double();
            for (int i = 0; i < 10; i++) {
                double angle = i * Math.PI / 5 - Math.PI / 2;
                double radius = i % 2 == 0 ? 14 : 6.5;
                double px = 14 + radius * Math.cos(angle);
                double py = 14 + radius * Math.sin(angle);
                if (i == 0) {
                    star.moveTo(px, py);
                } else {
                    star.lineTo(px, py);
                }
            }
            star.closePath();
            return star;
        }
    }

    /** 화면용 단서. 양쪽의 도형 묶음과 보이는 저울 방향만 담는다. */
    public record Clue(List<Piece> left, List<Piece> right, Side tilt) {
        public Clue {
            left = List.copyOf(left);
            right = List.copyOf(right);
            Objects.requireNonNull(tilt);
        }
    }

    private final JPanel scales = new JPanel(new GridLayout(0, 1));
    private final ButtonGroup answerGroup = new ButtonGroup();
    private final JLabel question = Ui.label("", 18, FrontendUi.DARK_MINT);
    private final JLabel progress = Ui.label("진행  —", 14, FrontendUi.DARK_MUTED);

    public ScaleReasoningPanel() {
        super(new BorderLayout(0, 15));
        setBackground(FrontendUi.DARK_BG);
        setBorder(new EmptyBorder(22, 30, 20, 30));

        JPanel header = Ui.panel(new BorderLayout(0, 16));
        JPanel status = Ui.panel(new BorderLayout());
        status.add(Ui.label("논리추론능력   /   측정", 14, FrontendUi.DARK_MUTED), BorderLayout.WEST);
        status.add(progress, BorderLayout.EAST);
        header.add(status, BorderLayout.NORTH);

        JPanel title = Ui.panel(new BorderLayout(0, 4));
        title.add(Ui.label("저울 추리", 32, Color.WHITE), BorderLayout.NORTH);
        title.add(question);
        header.add(title);
        add(header, BorderLayout.NORTH);

        scales.setBackground(FrontendUi.DARK_BOARD);
        scales.setBorder(BorderFactory.createLineBorder(FrontendUi.DARK_LINE));
        add(scales, BorderLayout.CENTER);

        JPanel footer = Ui.panel(new BorderLayout(0, 10));
        JPanel options = Ui.panel(new GridLayout(1, 4, 8, 0));
        for (Piece piece : Piece.values()) {
            JToggleButton button = createOptionButton(piece);
            answerGroup.add(button);
            options.add(button);
        }
        footer.add(options);
        footer.add(Ui.label("답안 제출은 아직 연결되지 않았어요.", 13, FrontendUi.DARK_MUTED),
                BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);
    }

    private static JToggleButton createOptionButton(Piece piece) {
        JToggleButton button = new ClickFeedback.ToggleButton(piece.letter + "  " + piece.name, piece);
        button.setContentAreaFilled(false);
        button.setOpaque(true);
        button.setFont(GameFonts.at(15f));
        button.setIconTextGap(8);
        button.setPreferredSize(new Dimension(110, 50));

        button.setForeground(Color.WHITE);
        button.setBackground(FrontendUi.DARK_BOARD);
        button.setBorder(OPTION_BORDER);
        return button;
    }

    public void showProblem(String prompt, List<Clue> clues, int current, int total) {
        List<Clue> rows = List.copyOf(clues);
        scales.removeAll();
        for (int index = 0; index < rows.size(); index++) {
            JPanel row = Ui.panel(new BorderLayout(8, 0));
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(index == 0 ? 0 : 1, 0, 0, 0, FrontendUi.DARK_LINE),
                    new EmptyBorder(3, 14, 3, 14)));
            row.add(Ui.label("저울 " + (index + 1), 14, FrontendUi.DARK_MUTED), BorderLayout.WEST);
            row.add(new Balance(rows.get(index)));
            scales.add(row);
        }
        question.setText(prompt);
        progress.setText("진행   " + current + " / " + total);
        answerGroup.clearSelection();
        revalidate();
        repaint();
    }

    private static final class Balance extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final Color STAND_COLOR = new Color(0x566A83);
        private static final Color BEAM_COLOR = new Color(0xD2DDE8);

        @SuppressWarnings("serial") // 화면용 단서는 Swing 패널과 함께 직렬화하지 않는다.
        private final Clue clue;

        Balance(Clue clue) {
            this.clue = clue;
            setOpaque(false);
            setPreferredSize(new Dimension(340, 88));
            String direction = switch (clue.tilt()) {
                case LEFT_DOWN -> "왼쪽이 낮음";
                case LEVEL -> "수평";
                case RIGHT_DOWN -> "오른쪽이 낮음";
            };
            getAccessibleContext().setAccessibleName("왼쪽 " + names(clue.left())
                    + ", 오른쪽 " + names(clue.right()) + ", " + direction);
        }

        private static String names(List<Piece> pieces) {
            return String.join(", ", pieces.stream().map(piece -> piece.name).toList());
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                double scale = Math.min(getWidth() / 350.0, getHeight() / 92.0);
                g.translate(getWidth() / 2.0, getHeight() / 2.0);
                g.scale(scale, scale);

                g.setColor(STAND_COLOR);
                g.fillPolygon(new int[]{0, -12, 12}, new int[]{5, 32, 32}, 3);
                g.fillRoundRect(-21, 30, 42, 5, 5, 5);

                double slope = switch (clue.tilt()) {
                    case LEFT_DOWN -> -0.10;
                    case LEVEL -> 0;
                    case RIGHT_DOWN -> 0.10;
                };
                g.translate(0, 5);
                g.rotate(Math.atan(slope));
                g.setColor(BEAM_COLOR);
                g.fillRoundRect(-155, -2, 310, 5, 5, 5);
                drawGroup(g, clue.left(), -90);
                drawGroup(g, clue.right(), 90);
                g.setColor(FrontendUi.DARK_GOLD);
                g.fillOval(-5, -5, 10, 10);
            } finally {
                g.dispose();
            }
        }

        private void drawGroup(Graphics2D g, List<Piece> group, int center) {
            int start = center - (group.size() * 31 - 3) / 2;
            for (int i = 0; i < group.size(); i++) {
                group.get(i).paintIcon(this, g, start + i * 31, -30);
            }
        }
    }

    public static void main(String[] args) {
        FrontendUi.showPreview("저울 추리 · 예시 데이터 미리보기", () -> {
            ScaleReasoningPanel panel = new ScaleReasoningPanel();
            panel.showProblem("저울을 보고 가장 무거운 물체 하나를 골라요.", List.of(
                    new Clue(List.of(Piece.BLOCK), List.of(Piece.BALL, Piece.BALL), Side.LEVEL),
                    new Clue(List.of(Piece.TRIANGLE), List.of(Piece.BLOCK, Piece.BLOCK), Side.RIGHT_DOWN),
                    new Clue(List.of(Piece.TRIANGLE), List.of(Piece.BALL, Piece.BALL, Piece.BALL), Side.LEFT_DOWN),
                    new Clue(List.of(Piece.STAR, Piece.STAR), List.of(Piece.TRIANGLE), Side.LEVEL)), 1, 7);
            return panel;
        }, 640, 700, null);
    }
}
