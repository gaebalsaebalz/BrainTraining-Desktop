package brainclassroom.game;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;

/** 큰 판에서 튕기며 움직이는 도형 중 조건에 맞는 하나를 찾는 주의집중 훈련 화면. */
@SuppressWarnings("serial")
public final class TreasureGame extends TrainingGamePanel {
    private static final long serialVersionUID = 1L;
    private static final Color BACKGROUND = GameTheme.forArea("attention").background();
    private static final Color BOARD_BACKGROUND = GameTheme.forArea("attention").playfield();
    private static final Color INK = GameTheme.INK;
    private static final Color CORRECT = new Color(34, 161, 91);
    private static final Color WRONG = new Color(221, 73, 73);
    private static final int MOTION_INTERVAL_MILLIS = 25;

    private final JComboBox<String> level = new ClickFeedback.ComboBox<>(new String[] {
        "쉬움 · 색 찾기", "보통 · 모양 찾기", "어려움 · 빠른 색·모양 찾기"
    });
    private final JLabel stats = new JLabel("정답 0개", SwingConstants.CENTER);
    private final JLabel message = new JLabel("게임 시작을 눌러 주세요.", SwingConstants.CENTER);
    private final JButton start = new ClickFeedback.Button("게임 시작");
    private final TreasureBoard board = new TreasureBoard();
    private final Random random;
    private final TimedTrainingSession session;
    private final Timer clock = new Timer(100, event -> updateClock());
    private final Timer advance = new Timer(AnswerReaction.DISPLAY_MILLIS, event -> advancePuzzle());
    private final Timer motion = new Timer(MOTION_INTERVAL_MILLIS, event -> advanceMotion());

    private TreasurePuzzle puzzle;
    private int selectedIndex = -1;
    private boolean showingResult;

    public TreasureGame() {
        this(new TimedTrainingSession(), new Random());
    }

    TreasureGame(TimedTrainingSession session, Random random) {
        super("attention");
        this.session = Objects.requireNonNull(session);
        this.random = Objects.requireNonNull(random);
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("움직이는 도형 찾기 화면은 EDT에서 생성해야 합니다.");
        }
        advance.setRepeats(false);
        setName("treasure-game");
        setLayout(new BorderLayout(16, 16));
        setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));
        setBackground(BACKGROUND);
        setPreferredSize(new Dimension(780, 850));
        setMinimumSize(new Dimension(720, 760));
        getAccessibleContext().setAccessibleName("움직이는 도형 찾기 게임");

        JPanel header = new JPanel(new GridLayout(0, 1, 0, 6));
        header.setOpaque(false);
        JLabel title = createLabel("움직이는 도형 찾기", 30, true);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        header.add(title);
        JLabel instruction = createLabel("판 안에서 움직이는 도형 중 주어진 색이나 모양을 클릭해요", 17, false);
        instruction.setHorizontalAlignment(SwingConstants.CENTER);
        header.add(instruction);
        stats.setName("treasure-stats");
        stats.setFont(GameFonts.at(16));
        stats.setForeground(INK);
        header.add(stats);
        add(header, BorderLayout.NORTH);

        add(board, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(10, 10));
        footer.setOpaque(false);
        message.setName("treasure-message");
        message.setFont(GameFonts.at(17));
        message.setForeground(INK);
        footer.add(message, BorderLayout.NORTH);

        JPanel controls = new JPanel();
        controls.setOpaque(false);
        level.setName("treasure-level");
        level.getAccessibleContext().setAccessibleName("시작 난이도");
        start.setName("treasure-start");
        start.getAccessibleContext().setAccessibleName("움직이는 도형 찾기 시작");
        start.addActionListener(event -> startGame());
        controls.add(level);
        controls.add(start);
        footer.add(controls, BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);

        puzzle = new TreasurePuzzle(1, random);
        board.showPuzzle();
        board.setShapeSelectionEnabled(false);
        board.updateDescription();
        applyAssessmentTheme(header, board, footer, message, level, start);
    }

    private static JLabel createLabel(String text, int size, boolean bold) {
        JLabel label = new JLabel(text);
        label.setFont(GameFonts.at(size));
        label.setForeground(INK);
        return label;
    }

    private void startGame() {
        startGame(level.getSelectedIndex());
    }

    /** 공통 준비 화면이 선택한 난이도로 제한시간을 시작한다. */
    public void startGame(int initialLevelIndex) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("움직이는 도형 찾기 게임은 EDT에서 시작해야 합니다.");
        }
        if (initialLevelIndex < 0 || initialLevelIndex > 2) {
            throw new IllegalArgumentException("시작 난이도는 0~2여야 합니다.");
        }
        stopTimers();
        level.setSelectedIndex(initialLevelIndex);
        session.start(initialLevelIndex);
        level.setEnabled(false);
        start.setEnabled(false);
        start.setText("게임 진행 중");
        newPuzzle();
        updateClock();
        clock.start();
    }

    @Override protected Random demoRandom() { return random; }
    @Override protected Object demoQuestion() { return puzzle; }
    @Override protected int demoCorrectCount() { return session.correctCount(); }
    @Override protected DemoPlayback.Target demoTarget() {
        return !session.isPlaying() || showingResult ? null
                : DemoPlayback.Target.point(board, () -> board.shapeCenter(puzzle.correctIndex()));
    }

    private void newPuzzle() {
        clearAnswerReaction();
        advance.stop();
        puzzle = new TreasurePuzzle(session.levelIndex() + 1, random);
        selectedIndex = -1;
        showingResult = false;
        message.setText(puzzle.conditionText());
        board.showPuzzle();
        board.setShapeSelectionEnabled(session.isPlaying());
        board.updateDescription();
        board.repaint();
        if (session.isPlaying()) {
            motion.restart();
        }
    }

    private void choose(int index) {
        if (expired() || showingResult || index < 0 || index >= puzzle.treasures().size()) {
            return;
        }
        selectedIndex = index;
        TimedTrainingSession.AnswerResult result = session.recordAnswer(puzzle.isCorrect(index));
        if (!result.accepted()) {
            showTimeout();
            return;
        }
        showingResult = true;
        motion.stop();
        showAnswerReaction(result.correct(), result.promoted() ? session.levelIndex() + 1 : 0);
        board.setShapeSelectionEnabled(false);
        if (result.correct()) {
            message.setText(result.promoted()
                    ? "정답! 다음 단계로 올라가요."
                    : "정답! 움직이는 도형을 찾았어요. +" + result.points() + "점");
        } else {
            message.setText("다른 도형이에요. 초록 표시를 확인해요.");
        }
        level.setSelectedIndex(session.levelIndex());
        updateClock();
        board.updateDescription();
        board.repaint();
        advance.restart();
    }

    private void advancePuzzle() {
        if (expired() || !showingResult) {
            return;
        }
        newPuzzle();
        updateClock();
    }

    private void advanceMotion() {
        if (!session.isPlaying() || showingResult) {
            return;
        }
        board.moveShapes();
        board.repaint();
    }

    private boolean expired() {
        if (!session.isPlaying()) {
            return true;
        }
        if (!session.expireIfNeeded()) {
            return false;
        }
        showTimeout();
        return true;
    }

    private void updateClock() {
        if (expired()) {
            return;
        }
        String levelProgress = session.levelIndex() < TimedTrainingSession.MAX_LEVEL_INDEX
                ? session.levelCorrectCount() + "/" + session.requiredCorrectCount()
                : session.levelCorrectCount() + "회";
        stats.setText("남은 시간 " + session.remainingSeconds() + "초  |  점수 "
                + session.score() + "점  |  정답 " + session.correctCount()
                + "개  |  단계 정답 " + levelProgress + "  |  " + level.getSelectedItem());
    }

    private void showTimeout() {
        stopTimers();
        showingResult = false;
        board.setShapeSelectionEnabled(false);
        level.setEnabled(true);
        start.setEnabled(true);
        start.setText("다시 시작");
        stats.setText("시간 종료 · 점수 " + session.score() + "점 · 정답 "
                + session.correctCount() + "개");
        message.setText(session.durationSeconds() + "초 도전이 끝났습니다.");
        firePropertyChange(TrainingSummary.PROPERTY, null,
                new TrainingSummary(session.correctCount(), "시간 종료", session.score()));
        board.updateDescription();
        board.repaint();
    }

    private void stopTimers() {
        clock.stop();
        advance.stop();
        motion.stop();
    }

    /** 다른 화면으로 이동할 때 시계와 다음 문제 타이머를 정리한다. */
    public void stopGame() {
        clearAnswerReaction();
        stopTimers();
        board.feedback.reset();
    }

    private static final class MovingShape {
        private final int index;
        private double centerX;
        private double centerY;
        private double velocityX;
        private double velocityY;

        private MovingShape(int index, double centerX, double centerY,
                double velocityX, double velocityY) {
            this.index = index;
            this.centerX = centerX;
            this.centerY = centerY;
            this.velocityX = velocityX;
            this.velocityY = velocityY;
        }
    }

    private final class TreasureBoard extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int CONDITION_HEIGHT = 102;
        private final List<MovingShape> movingShapes = new ArrayList<>();
        private boolean selectionEnabled;
        private int motionWidth = 710;
        private int motionHeight = 590;
        private final ClickFeedback.Regions feedback = new ClickFeedback.Regions(this, point -> {
            if (!selectionEnabled) return null;
            int index = shapeIndexAt(point.x, point.y);
            if (index < 0) return null;
            Point center = shapeCenter(index);
            int size = shapeSize() + 20;
            return new java.awt.Rectangle(center.x - size / 2, center.y - size / 2, size, size);
        });

        @Override public void paint(Graphics graphics) {
            super.paint(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            feedback.paint(g);
            g.dispose();
        }

        private TreasureBoard() {
            setName("treasure-board");
            setOpaque(true);
            setBackground(BOARD_BACKGROUND);
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(3, 3, 3, 3));
            setPreferredSize(new Dimension(710, 590));
            setMinimumSize(new Dimension(650, 500));
            setFocusable(true);
            getAccessibleContext().setAccessibleName("움직이는 도형 판");
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent event) {
                    if (!selectionEnabled) {
                        return;
                    }
                    requestFocusInWindow();
                    int index = shapeIndexAt(event.getX(), event.getY());
                    if (index >= 0) {
                        choose(index);
                    }
                }
            });
        }

        private void showPuzzle() {
            feedback.reset();
            movingShapes.clear();
            motionWidth = boardWidth();
            motionHeight = boardHeight();
            Rectangle2D.Double arena = arenaBounds(motionWidth, motionHeight);
            int count = puzzle.treasures().size();
            int columns = count == 12 ? 4 : 3;
            int rows = (count + columns - 1) / columns;
            double cellWidth = arena.width / columns;
            double cellHeight = arena.height / rows;
            double step = puzzle.speedPixelsPerSecond() * MOTION_INTERVAL_MILLIS / 1000.0;
            for (int index = 0; index < count; index++) {
                int column = index % columns;
                int row = index / columns;
                double jitterX = (random.nextDouble() - 0.5) * cellWidth * 0.22;
                double jitterY = (random.nextDouble() - 0.5) * cellHeight * 0.22;
                double centerX = arena.x + cellWidth * (column + 0.5) + jitterX;
                double centerY = arena.y + cellHeight * (row + 0.5) + jitterY;
                double angle;
                do {
                    angle = random.nextDouble() * Math.PI * 2;
                } while (Math.abs(Math.cos(angle)) < 0.24
                        || Math.abs(Math.sin(angle)) < 0.24);
                movingShapes.add(new MovingShape(index, centerX, centerY,
                        Math.cos(angle) * step, Math.sin(angle) * step));
            }
            updateDescription();
        }

        private void setShapeSelectionEnabled(boolean enabled) {
            selectionEnabled = enabled;
            updateDescription();
        }

        private void moveShapes() {
            ensureMotionBounds();
            Rectangle2D.Double arena = arenaBounds(motionWidth, motionHeight);
            double radius = shapeSize() / 2.0 + 4;
            for (MovingShape moving : movingShapes) {
                moving.centerX += moving.velocityX;
                moving.centerY += moving.velocityY;
                bounceOffWalls(moving, arena, radius);
            }
            for (int first = 0; first < movingShapes.size(); first++) {
                for (int second = first + 1; second < movingShapes.size(); second++) {
                    separateAndBounce(movingShapes.get(first), movingShapes.get(second), radius);
                }
            }
            for (MovingShape moving : movingShapes) {
                bounceOffWalls(moving, arena, radius);
            }
        }

        private void ensureMotionBounds() {
            int width = boardWidth();
            int height = boardHeight();
            if (width == motionWidth && height == motionHeight) {
                return;
            }
            Rectangle2D.Double oldArena = arenaBounds(motionWidth, motionHeight);
            Rectangle2D.Double newArena = arenaBounds(width, height);
            for (MovingShape moving : movingShapes) {
                double relativeX = (moving.centerX - oldArena.x) / oldArena.width;
                double relativeY = (moving.centerY - oldArena.y) / oldArena.height;
                moving.centerX = newArena.x + relativeX * newArena.width;
                moving.centerY = newArena.y + relativeY * newArena.height;
            }
            motionWidth = width;
            motionHeight = height;
        }

        private void separateAndBounce(MovingShape first, MovingShape second, double radius) {
            double deltaX = second.centerX - first.centerX;
            double deltaY = second.centerY - first.centerY;
            double distance = Math.hypot(deltaX, deltaY);
            double minimumDistance = radius * 2 + 2;
            if (distance >= minimumDistance) {
                return;
            }
            if (distance < 0.001) {
                deltaX = 1;
                deltaY = 0;
                distance = 1;
            }
            double normalX = deltaX / distance;
            double normalY = deltaY / distance;
            double overlap = minimumDistance - distance;
            first.centerX -= normalX * overlap / 2;
            first.centerY -= normalY * overlap / 2;
            second.centerX += normalX * overlap / 2;
            second.centerY += normalY * overlap / 2;
            double relativeSpeed = (second.velocityX - first.velocityX) * normalX
                    + (second.velocityY - first.velocityY) * normalY;
            if (relativeSpeed < 0) {
                first.velocityX += relativeSpeed * normalX;
                first.velocityY += relativeSpeed * normalY;
                second.velocityX -= relativeSpeed * normalX;
                second.velocityY -= relativeSpeed * normalY;
            }
        }

        private void bounceOffWalls(MovingShape moving, Rectangle2D.Double arena, double radius) {
            double minimumX = arena.x + radius;
            double maximumX = arena.getMaxX() - radius;
            double minimumY = arena.y + radius;
            double maximumY = arena.getMaxY() - radius;
            if (moving.centerX <= minimumX) {
                moving.centerX = minimumX;
                moving.velocityX = Math.abs(moving.velocityX);
            } else if (moving.centerX >= maximumX) {
                moving.centerX = maximumX;
                moving.velocityX = -Math.abs(moving.velocityX);
            }
            if (moving.centerY <= minimumY) {
                moving.centerY = minimumY;
                moving.velocityY = Math.abs(moving.velocityY);
            } else if (moving.centerY >= maximumY) {
                moving.centerY = maximumY;
                moving.velocityY = -Math.abs(moving.velocityY);
            }
        }

        private int shapeIndexAt(int x, int y) {
            ensureMotionBounds();
            double hitRadius = shapeSize() * 0.57;
            for (int index = movingShapes.size() - 1; index >= 0; index--) {
                MovingShape moving = movingShapes.get(index);
                if (Point.distance(x, y, moving.centerX, moving.centerY) <= hitRadius) {
                    return moving.index;
                }
            }
            return -1;
        }

        private Point shapeCenter(int index) {
            ensureMotionBounds();
            for (MovingShape moving : movingShapes) {
                if (moving.index == index) {
                    return new Point((int) Math.round(moving.centerX),
                            (int) Math.round(moving.centerY));
                }
            }
            throw new IllegalArgumentException("도형 번호를 확인해 주세요.");
        }

        private int shapeCount() {
            return movingShapes.size();
        }

        private int shapeSize() {
            return switch (puzzle.level()) {
                case 1 -> 66;
                case 2 -> 58;
                case 3 -> 52;
                default -> throw new IllegalStateException();
            };
        }

        private int boardWidth() {
            return getWidth() > 100 ? getWidth() : getPreferredSize().width;
        }

        private int boardHeight() {
            return getHeight() > 100 ? getHeight() : getPreferredSize().height;
        }

        private Rectangle2D.Double arenaBounds(int width, int height) {
            return new Rectangle2D.Double(20, CONDITION_HEIGHT + 20,
                    Math.max(1, width - 40), Math.max(1, height - CONDITION_HEIGHT - 42));
        }

        private void updateDescription() {
            if (puzzle == null) {
                return;
            }
            String state = showingResult
                    ? (puzzle.isCorrect(selectedIndex) ? "정답을 찾았습니다." : "선택이 다릅니다.")
                    : selectionEnabled ? "도형이 움직이며 선택할 수 있습니다."
                            : "선택이 멈췄습니다.";
            getAccessibleContext().setAccessibleDescription(puzzle.conditionText()
                    + ", 움직이는 도형 " + puzzle.treasures().size() + "개, 초당 "
                    + puzzle.speedPixelsPerSecond() + "픽셀. " + state);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (puzzle == null) {
                return;
            }
            ensureMotionBounds();
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                paintCondition(g);
                Rectangle2D.Double arena = arenaBounds(motionWidth, motionHeight);
                g.setColor(new Color(255, 255, 255, 205));
                g.fillRoundRect((int) arena.x, (int) arena.y,
                        (int) arena.width, (int) arena.height, 30, 30);
                g.setColor(new Color(116, 188, 139));
                g.setStroke(new BasicStroke(4f));
                g.drawRoundRect((int) arena.x, (int) arena.y,
                        (int) arena.width, (int) arena.height, 30, 30);

                int size = shapeSize();
                int markerOffset = size / 2;
                for (MovingShape moving : movingShapes) {
                    TreasurePuzzle.Treasure treasure = puzzle.treasures().get(moving.index);
                    int centerX = (int) Math.round(moving.centerX);
                    int centerY = (int) Math.round(moving.centerY);
                    paintTreasure(g, treasure.shape(), colorOf(treasure.color()),
                            centerX, centerY, size);
                    if (showingResult && moving.index == puzzle.correctIndex()) {
                        paintSelectionRing(g, true, centerX, centerY, size);
                        paintResultMark(g, true, centerX + markerOffset, centerY - markerOffset);
                    } else if (showingResult && moving.index == selectedIndex) {
                        paintSelectionRing(g, false, centerX, centerY, size);
                        paintResultMark(g, false, centerX + markerOffset, centerY - markerOffset);
                    }
                }
            } finally {
                g.dispose();
            }
        }

        private void paintCondition(Graphics2D g) {
            int cardWidth = Math.min(460, motionWidth - 56);
            int cardX = (motionWidth - cardWidth) / 2;
            g.setColor(new Color(42, 82, 64, 35));
            g.fillRoundRect(cardX + 4, 14, cardWidth, 82, 26, 26);
            g.setColor(new Color(255, 253, 239));
            g.fillRoundRect(cardX, 10, cardWidth, 82, 26, 26);
            g.setColor(new Color(238, 188, 65));
            g.setStroke(new BasicStroke(3f));
            g.drawRoundRect(cardX, 10, cardWidth, 82, 26, 26);

            int iconX = cardX + 60;
            int iconY = 51;
            if (puzzle.rule() == TreasurePuzzle.Rule.COLOR) {
                g.setColor(colorOf(puzzle.target().color()));
                g.fillOval(iconX - 26, iconY - 26, 52, 52);
                g.setColor(colorOf(puzzle.target().color()).darker());
                g.setStroke(new BasicStroke(3f));
                g.drawOval(iconX - 26, iconY - 26, 52, 52);
            } else {
                paintTreasure(g, puzzle.target().shape(), new Color(73, 100, 84),
                        iconX, iconY, 52);
            }

            String condition = puzzle.rule() == TreasurePuzzle.Rule.COLOR
                    ? puzzle.target().color().label() + " 색"
                    : puzzle.target().shape().label() + " 모양";
            g.setColor(INK);
            g.setFont(GameFonts.at(15));
            g.drawString("움직이는 도형에서", cardX + 108, 39);
            g.setFont(GameFonts.at(24));
            g.drawString(condition + "을 클릭해요", cardX + 108, 70);
        }
    }

    private static void paintSelectionRing(Graphics2D g, boolean correct,
            int centerX, int centerY, int size) {
        int radius = size / 2 + 7;
        g.setColor(correct ? CORRECT : WRONG);
        g.setStroke(new BasicStroke(5f));
        g.drawOval(centerX - radius, centerY - radius, radius * 2, radius * 2);
    }

    private static void paintResultMark(Graphics2D g, boolean correct, int centerX, int centerY) {
        g.setColor(correct ? CORRECT : WRONG);
        g.fillOval(centerX - 17, centerY - 17, 34, 34);
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (correct) {
            g.drawLine(centerX - 8, centerY, centerX - 2, centerY + 7);
            g.drawLine(centerX - 2, centerY + 7, centerX + 9, centerY - 7);
        } else {
            g.drawLine(centerX - 7, centerY - 7, centerX + 7, centerY + 7);
            g.drawLine(centerX + 7, centerY - 7, centerX - 7, centerY + 7);
        }
    }

    private static Color colorOf(TreasurePuzzle.TreasureColor color) {
        return switch (color) {
            case RED -> new Color(231, 77, 81);
            case ORANGE -> new Color(242, 145, 54);
            case GREEN -> new Color(52, 166, 105);
            case BLUE -> new Color(55, 132, 211);
            case PURPLE -> new Color(132, 88, 197);
            case PINK -> new Color(225, 92, 156);
        };
    }

    private static void paintTreasure(Graphics2D g, TreasurePuzzle.TreasureShape shape,
            Color color, int centerX, int centerY, int size) {
        Shape outline = shapeOf(shape, centerX, centerY, size);
        g.setColor(new Color(43, 58, 50, 45));
        g.translate(0, 5);
        g.fill(outline);
        g.translate(0, -5);
        g.setColor(color);
        g.fill(outline);
        g.setColor(color.darker());
        g.setStroke(new BasicStroke(Math.max(2f, size / 24f),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(outline);
        g.setColor(new Color(255, 255, 255, 155));
        g.setStroke(new BasicStroke(Math.max(3f, size / 14f), BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND));
        g.drawLine(centerX - size / 6, centerY - size / 5,
                centerX - size / 12, centerY - size / 4);
    }

    private static Shape shapeOf(TreasurePuzzle.TreasureShape shape,
            int centerX, int centerY, int size) {
        double radius = size / 2.0;
        return switch (shape) {
            case STAR -> regularStar(centerX, centerY, radius, radius * 0.45, 5, -Math.PI / 2);
            case DIAMOND -> polygon(new double[] {
                centerX, centerY - radius,
                centerX + radius * 0.82, centerY,
                centerX, centerY + radius,
                centerX - radius * 0.82, centerY
            });
            case CIRCLE -> new Ellipse2D.Double(centerX - radius, centerY - radius,
                    size, size);
            case TRIANGLE -> polygon(new double[] {
                centerX, centerY - radius,
                centerX + radius * 0.92, centerY + radius * 0.78,
                centerX - radius * 0.92, centerY + radius * 0.78
            });
            case HEART -> heart(centerX, centerY, radius);
            case HEXAGON -> regularPolygon(centerX, centerY, radius, 6, -Math.PI / 2);
        };
    }

    private static Shape regularStar(double centerX, double centerY, double outerRadius,
            double innerRadius, int points, double angle) {
        Path2D path = new Path2D.Double();
        for (int index = 0; index < points * 2; index++) {
            double radius = index % 2 == 0 ? outerRadius : innerRadius;
            double current = angle + Math.PI * index / points;
            double x = centerX + Math.cos(current) * radius;
            double y = centerY + Math.sin(current) * radius;
            if (index == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        path.closePath();
        return path;
    }

    private static Shape regularPolygon(double centerX, double centerY, double radius,
            int sides, double angle) {
        Path2D path = new Path2D.Double();
        for (int index = 0; index < sides; index++) {
            double current = angle + Math.PI * 2 * index / sides;
            double x = centerX + Math.cos(current) * radius;
            double y = centerY + Math.sin(current) * radius;
            if (index == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        path.closePath();
        return path;
    }

    private static Shape polygon(double[] points) {
        Path2D path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int index = 2; index < points.length; index += 2) {
            path.lineTo(points[index], points[index + 1]);
        }
        path.closePath();
        return path;
    }

    private static Shape heart(double centerX, double centerY, double radius) {
        GeneralPath path = new GeneralPath();
        path.moveTo(centerX, centerY + radius * 0.85);
        path.curveTo(centerX - radius * 1.15, centerY + radius * 0.15,
                centerX - radius * 0.95, centerY - radius * 0.72,
                centerX - radius * 0.4, centerY - radius * 0.55);
        path.curveTo(centerX - radius * 0.1, centerY - radius * 0.48,
                centerX, centerY - radius * 0.2,
                centerX, centerY - radius * 0.1);
        path.curveTo(centerX, centerY - radius * 0.2,
                centerX + radius * 0.1, centerY - radius * 0.48,
                centerX + radius * 0.4, centerY - radius * 0.55);
        path.curveTo(centerX + radius * 0.95, centerY - radius * 0.72,
                centerX + radius * 1.15, centerY + radius * 0.15,
                centerX, centerY + radius * 0.85);
        path.closePath();
        return path;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            for (String key : new String[] {"Label.font", "Button.font", "ComboBox.font"}) {
                UIManager.put(key, GameFonts.at(14));
            }
            TreasureGame game = new TreasureGame();
            JFrame frame = new JFrame("두뇌교실 · 움직이는 도형 찾기");
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.setContentPane(game);
            frame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosed(WindowEvent event) {
                    game.stopGame();
                }
            });
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
