package brainclassroom.game;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Path2D;
import java.util.Random;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** 색 또는 인형 모양 규칙에 맞는 출구까지 레일을 잇는 Swing 훈련 게임. */
@SuppressWarnings("serial")
public final class SortingGame extends TrainingGamePanel {
    private static final long serialVersionUID = 1L;
    private static final Color BACKGROUND = GameTheme.forArea("flexibility").background();
    private static final Color INK = GameTheme.INK;
    private static final Color ACCENT = new Color(46, 126, 171);

    private final JComboBox<String> level = new ClickFeedback.ComboBox<>(new String[] {
        "쉬움 · 색깔 2출구", "보통 · 인형 모양 2출구", "어려움 · 규칙 전환"
    });
    private final JLabel stats = label("정답 0개", 16, true);
    private final JLabel ruleLabel = label("색깔이 같은 인형 출구로!", 26, true);
    private final JLabel hint = label("게임 시작을 누르면 트레일러가 와요.", 16, false);
    private final JButton start = new ClickFeedback.Button("게임 시작");
    private final RailSortingBoard railBoard = new RailSortingBoard();
    private final TimedTrainingSession session;
    private final Random random;
    private final Timer clock = new Timer(100, event -> updateClock());
    private final Timer advance = new Timer(AnswerReaction.DISPLAY_MILLIS, event -> advancePuzzle());
    private final Timer trailerAnimation = new Timer(16, event -> animateTrailer());

    private SortingPuzzle puzzle;
    private SortingPuzzle.Rule lastHardRule;
    private boolean transitioning;
    private int selectedIndex = -1;
    private boolean selectedCorrect;
    private int promotedLevel;

    public SortingGame() {
        this(new TimedTrainingSession(), new Random());
    }

    SortingGame(TimedTrainingSession session, Random random) {
        super("flexibility");
        this.session = java.util.Objects.requireNonNull(session);
        this.random = java.util.Objects.requireNonNull(random);
        setName("sorting-game");
        setLayout(new BorderLayout(12, 12));
        setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        setBackground(BACKGROUND);
        setPreferredSize(new Dimension(820, 850));
        setMinimumSize(new Dimension(720, 720));

        JPanel header = new JPanel(new GridLayout(0, 1, 0, 5));
        header.setOpaque(false);
        JLabel title = label("장난감 분류 공장", 30, true);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        stats.setName("sorting-stats");
        stats.getAccessibleContext().setAccessibleName("게임 진행 상황");
        stats.setHorizontalAlignment(SwingConstants.CENTER);
        header.add(title);
        header.add(stats);
        add(header, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(8, 8));
        center.setOpaque(false);
        ruleLabel.setName("sorting-rule");
        ruleLabel.setHorizontalAlignment(SwingConstants.CENTER);
        ruleLabel.setForeground(ACCENT.darker());
        center.add(ruleLabel, BorderLayout.NORTH);
        center.add(railBoard, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(12, 8));
        footer.setOpaque(false);
        hint.setName("sorting-hint");
        hint.getAccessibleContext().setAccessibleName("문제 안내와 결과");
        hint.setHorizontalAlignment(SwingConstants.CENTER);
        footer.add(hint, BorderLayout.NORTH);
        JPanel controls = new JPanel();
        controls.setOpaque(false);
        level.setName("sorting-level");
        level.getAccessibleContext().setAccessibleName("시작 난이도");
        start.setName("sorting-start");
        start.getAccessibleContext().setAccessibleName("장난감 분류 게임 시작");
        start.setFont(GameFonts.at(16));
        start.addActionListener(event -> startGame());
        controls.add(level);
        controls.add(start);
        footer.add(controls, BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);

        advance.setRepeats(false);
        trailerAnimation.setCoalesce(true);
        newPuzzle();
        applyAssessmentTheme(header, center, footer, hint, level, start);
        getAccessibleContext().setAccessibleName("장난감 분류 공장 게임");
        getAccessibleContext().setAccessibleDescription(
                "분기점에서 그림 출구까지 레일을 드래그해 곰과 로봇 트레일러를 보내는 게임");
    }

    /** 다른 화면으로 이동할 때 제한시간, 문제 전환과 트레일러 타이머를 정리한다. */
    public void stopGame() {
        clearAnswerReaction();
        clock.stop();
        advance.stop();
        trailerAnimation.stop();
        railBoard.cancelInteraction();
    }

    private void startGame() {
        startGame(level.getSelectedIndex());
    }

    /** 공통 준비 화면이 선택한 난이도로 제한시간을 시작한다. */
    public void startGame(int initialLevelIndex) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("분류 게임은 EDT에서 시작해야 합니다.");
        }
        if (initialLevelIndex < 0 || initialLevelIndex > 2) {
            throw new IllegalArgumentException("시작 난이도는 0~2여야 합니다.");
        }
        stopGame();
        level.setSelectedIndex(initialLevelIndex);
        session.start(initialLevelIndex);
        level.setEnabled(false);
        start.setEnabled(false);
        start.setText("게임 진행 중");
        lastHardRule = null;
        newPuzzle();
        updateStats();
        clock.start();
    }

    @Override protected Random demoRandom() { return random; }
    @Override protected Object demoQuestion() { return puzzle; }
    @Override protected int demoCorrectCount() { return session.correctCount(); }
    @Override protected DemoPlayback.Target demoTarget() {
        return !session.isPlaying() || transitioning ? null
                : new DemoPlayback.Target(railBoard, railBoard::junctionPoint,
                        () -> railBoard.exitDropPoint(puzzle.correctIndex()));
    }

    private void newPuzzle() {
        clearAnswerReaction();
        trailerAnimation.stop();
        int levelIndex = session.isPlaying() ? session.levelIndex() : level.getSelectedIndex();
        level.setSelectedIndex(levelIndex);
        if (levelIndex == 2) {
            SortingPuzzle.Rule nextRule = lastHardRule == null
                    ? (random.nextBoolean() ? SortingPuzzle.Rule.COLOR : SortingPuzzle.Rule.SHAPE)
                    : lastHardRule == SortingPuzzle.Rule.COLOR
                            ? SortingPuzzle.Rule.SHAPE : SortingPuzzle.Rule.COLOR;
            puzzle = new SortingPuzzle(3, nextRule, random);
            lastHardRule = nextRule;
        } else {
            lastHardRule = null;
            puzzle = new SortingPuzzle(levelIndex + 1, random);
        }
        transitioning = false;
        selectedIndex = -1;
        selectedCorrect = false;
        ruleLabel.setText(puzzle.rule() == SortingPuzzle.Rule.COLOR
                ? "색깔이 같은 인형 출구로!" : "모양이 같은 인형 출구로!");
        ruleLabel.getAccessibleContext().setAccessibleName("현재 규칙: " + puzzle.rule().label());
        railBoard.resetForPuzzle();
        if (session.isPlaying()) {
            hint.setText("분기점에서 알맞은 그림 출구까지 레일을 이어요.");
        }
    }

    private void choose(int optionIndex) {
        if (!session.isPlaying() || transitioning || expired()) {
            return;
        }
        TimedTrainingSession.AnswerResult result = session.recordAnswer(
                puzzle.isCorrect(optionIndex));
        if (!result.accepted()) {
            showTimeout();
            return;
        }
        transitioning = true;
        selectedIndex = optionIndex;
        selectedCorrect = result.correct();
        promotedLevel = result.promoted() ? session.levelIndex() + 1 : 0;
        railBoard.commitRoute(optionIndex);
        hint.setText(result.correct()
                ? result.promoted() ? "정답! 다음 단계 공장이 열렸어요." : "정답! 다음 인형이 와요."
                : "다른 출구예요. 새 인형으로 다시 도전해요.");
        updateStats();
        trailerAnimation.restart();
    }

    private void animateTrailer() {
        if (!railBoard.advanceTrailer()) {
            return;
        }
        trailerAnimation.stop();
        showAnswerReaction(selectedCorrect, promotedLevel);
        advance.restart();
    }

    private void advancePuzzle() {
        if (expired()) {
            return;
        }
        newPuzzle();
        updateStats();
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
        updateStats();
    }

    private void updateStats() {
        String levelProgress = session.levelIndex() < TimedTrainingSession.MAX_LEVEL_INDEX
                ? session.levelCorrectCount() + "/" + session.requiredCorrectCount()
                : session.levelCorrectCount() + "회";
        stats.setText("남은 시간 " + session.remainingSeconds() + "초  |  점수 "
                + session.score() + "점  |  정답 " + session.correctCount()
                + "개  |  단계 정답 " + levelProgress + "  |  " + level.getSelectedItem());
    }

    private void showTimeout() {
        stopGame();
        transitioning = true;
        level.setEnabled(true);
        start.setEnabled(true);
        start.setText("다시 시작");
        stats.setText("시간 종료 · 점수 " + session.score() + "점 · 정답 "
                + session.correctCount() + "개");
        hint.setText(session.durationSeconds() + "초 분류가 끝났어요.");
        firePropertyChange(TrainingSummary.PROPERTY, null,
                new TrainingSummary(session.correctCount(), "시간 종료", session.score()));
        railBoard.repaint();
    }

    private static JLabel label(String text, int size, boolean bold) {
        JLabel label = new JLabel(text);
        label.setFont(GameFonts.at(size));
        label.setForeground(INK);
        return label;
    }

    /** 그림 출구와 레일 드래그, 인형 트레일러 이동을 한 화면에서 처리한다. */
    private final class RailSortingBoard extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int EXIT_WIDTH = 164;
        private static final int EXIT_HEIGHT = 136;
        private static final int JUNCTION_RADIUS = 30;

        private boolean dragging;
        private Point dragPoint;
        private int selectedExit = -1;
        private double trailerProgress;
        private final ClickFeedback.Regions feedback = new ClickFeedback.Regions(this, point -> {
            if (!inputAvailable()) return null;
            Point junction = junctionPoint();
            if (near(point, junction, JUNCTION_RADIUS)) {
                return new Rectangle(junction.x - JUNCTION_RADIUS, junction.y - JUNCTION_RADIUS,
                        JUNCTION_RADIUS * 2, JUNCTION_RADIUS * 2);
            }
            int exit = exitAt(point);
            return exit >= 0 ? exitBounds(exit) : null;
        });

        @Override public void paint(Graphics graphics) {
            super.paint(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            feedback.paint(g);
            g.dispose();
        }

        private RailSortingBoard() {
            setName("sorting-rail-board");
            setOpaque(false);
            setFocusable(true);
            setPreferredSize(new Dimension(740, 510));
            getAccessibleContext().setAccessibleName("장난감 트레일러 레일 연결판");

            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent event) {
                    if (!inputAvailable() || !near(event.getPoint(), junctionPoint(),
                            JUNCTION_RADIUS)) {
                        return;
                    }
                    requestFocusInWindow();
                    dragging = true;
                    dragPoint = event.getPoint();
                    repaint();
                }

                @Override
                public void mouseDragged(MouseEvent event) {
                    if (!dragging || !inputAvailable()) {
                        return;
                    }
                    dragPoint = event.getPoint();
                    repaint();
                }

                @Override
                public void mouseReleased(MouseEvent event) {
                    if (!dragging) {
                        return;
                    }
                    dragging = false;
                    dragPoint = event.getPoint();
                    int exit = inputAvailable() ? exitAt(dragPoint) : -1;
                    if (exit >= 0) {
                        feedback.pulse(exitBounds(exit));
                        choose(exit);
                    } else if (session.isPlaying() && !transitioning) {
                        hint.setText("분기점에서 그림 출구까지 레일을 이어 주세요.");
                    }
                    repaint();
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
            installExitKey(KeyEvent.VK_1, 0);
            installExitKey(KeyEvent.VK_2, 1);
        }

        private void installExitKey(int keyCode, int exitIndex) {
            String actionName = "sorting-exit-" + exitIndex;
            getInputMap(JComponent.WHEN_FOCUSED).put(
                    KeyStroke.getKeyStroke(keyCode, 0), actionName);
            getActionMap().put(actionName, new AbstractAction() {
                private static final long serialVersionUID = 1L;

                @Override
                public void actionPerformed(java.awt.event.ActionEvent event) {
                    if (inputAvailable()) {
                        choose(exitIndex);
                    }
                }
            });
        }

        private boolean inputAvailable() {
            return session.isPlaying() && !transitioning && selectedExit < 0;
        }

        private void resetForPuzzle() {
            feedback.reset();
            dragging = false;
            dragPoint = null;
            selectedExit = -1;
            trailerProgress = 0.0;
            updateAccessibleDescription();
            repaint();
        }

        private void cancelInteraction() {
            feedback.reset();
            dragging = false;
            dragPoint = null;
            repaint();
        }

        private void commitRoute(int exitIndex) {
            selectedExit = exitIndex;
            trailerProgress = 0.0;
            updateAccessibleDescription();
            repaint();
        }

        /** 한 프레임을 진행하고 출구에 도착했으면 true를 반환한다. */
        private boolean advanceTrailer() {
            if (selectedExit < 0) {
                return true;
            }
            trailerProgress = Math.min(1.0, trailerProgress + 0.025);
            repaint();
            return trailerProgress >= 1.0;
        }

        private void updateAccessibleDescription() {
            if (puzzle == null) {
                return;
            }
            StringBuilder description = new StringBuilder();
            description.append(puzzle.toy().color()).append(' ')
                    .append(puzzle.toy().shape()).append(" 트레일러. 현재 규칙은 ")
                    .append(puzzle.rule().label()).append(". ");
            for (int index = 0; index < puzzle.options().size(); index++) {
                SortingPuzzle.Toy option = puzzle.options().get(index);
                description.append(index == 0 ? "왼쪽" : "오른쪽").append(" 출구는 ")
                        .append(option.color()).append(' ').append(option.shape()).append(". ");
            }
            description.append("분기점에서 출구까지 레일을 드래그하세요.");
            getAccessibleContext().setAccessibleDescription(description.toString());
        }

        private Point junctionPoint() {
            return new Point(getWidth() / 2, Math.max(250, getHeight() * 62 / 100));
        }

        private Point trailerStartPoint() {
            return new Point(getWidth() / 2, getHeight() - 54);
        }

        private Rectangle exitBounds(int index) {
            int centerX = index == 0 ? getWidth() / 4 : getWidth() * 3 / 4;
            return new Rectangle(centerX - EXIT_WIDTH / 2, 22, EXIT_WIDTH, EXIT_HEIGHT);
        }

        private Point exitDropPoint(int index) {
            Rectangle bounds = exitBounds(index);
            return new Point(bounds.x + bounds.width / 2, bounds.y + bounds.height / 2);
        }

        private Point exitRailPoint(int index) {
            Rectangle bounds = exitBounds(index);
            return new Point(bounds.x + bounds.width / 2, bounds.y + bounds.height);
        }

        private int exitAt(Point point) {
            for (int index = 0; index < 2; index++) {
                if (exitBounds(index).contains(point)) {
                    return index;
                }
            }
            return -1;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = prepare(graphics);
            try {
                int width = getWidth();
                int height = getHeight();
                g.setColor(GameTheme.forArea("flexibility").playfield());
                g.fillRoundRect(10, 8, width - 20, height - 16, 34, 34);
                g.setColor(GameTheme.forArea("flexibility").surface());
                g.setStroke(new BasicStroke(3));
                g.drawRoundRect(10, 8, width - 20, height - 16, 34, 34);

                drawExits(g);
                Point junction = junctionPoint();
                Point startPoint = trailerStartPoint();
                Path2D incoming = new Path2D.Double();
                incoming.moveTo(startPoint.x, startPoint.y + 28);
                incoming.lineTo(junction.x, junction.y);
                drawRail(g, incoming, false);
                drawGuideBranches(g, junction);

                if (selectedExit >= 0) {
                    drawRail(g, branchPath(junction, exitRailPoint(selectedExit)), false);
                } else if (dragging && dragPoint != null) {
                    drawRail(g, branchPath(junction, dragPoint), true);
                }

                g.setColor(new Color(251, 205, 82));
                g.fillOval(junction.x - 18, junction.y - 18, 36, 36);
                g.setColor(new Color(126, 89, 35));
                g.setStroke(new BasicStroke(4));
                g.drawOval(junction.x - 18, junction.y - 18, 36, 36);

                Point trailer = trailerPosition(junction, startPoint);
                drawTrailer(g, trailer.x, trailer.y, puzzle.toy(), 78);
            } finally {
                g.dispose();
            }
        }

        private void drawExits(Graphics2D g) {
            for (int index = 0; index < 2; index++) {
                Rectangle bounds = exitBounds(index);
                Color border = new Color(119, 151, 159);
                int thickness = 3;
                if (index == selectedIndex) {
                    border = selectedCorrect ? new Color(43, 158, 92)
                            : new Color(218, 75, 70);
                    thickness = 7;
                } else if (selectedIndex >= 0 && index == puzzle.correctIndex()) {
                    border = new Color(43, 158, 92);
                    thickness = 6;
                }
                g.setColor(new Color(252, 253, 249));
                g.fillRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 28, 28);
                g.setColor(border);
                g.setStroke(new BasicStroke(thickness));
                g.drawRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 28, 28);
                SortingPuzzle.Toy option = puzzle.options().get(index);
                drawDoll(g, bounds.x + bounds.width / 2,
                        bounds.y + bounds.height / 2 + 7, option, 82);
            }
        }

        private void drawGuideBranches(Graphics2D g, Point junction) {
            for (int index = 0; index < 2; index++) {
                Path2D guide = branchPath(junction, exitRailPoint(index));
                g.setColor(new Color(91, 120, 129, 70));
                g.setStroke(new BasicStroke(5, BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND, 10f, new float[] {9f, 12f}, 0f));
                g.draw(guide);
            }
        }

        private Point trailerPosition(Point junction, Point startPoint) {
            if (selectedExit < 0) {
                return startPoint;
            }
            if (trailerProgress < 0.28) {
                double progress = trailerProgress / 0.28;
                return new Point(startPoint.x,
                        interpolate(startPoint.y, junction.y, progress));
            }
            double progress = (trailerProgress - 0.28) / 0.72;
            Point end = exitRailPoint(selectedExit);
            double controlX = junction.x + (end.x - junction.x) * 0.28;
            double controlY = junction.y - 95;
            return new Point(quadratic(junction.x, controlX, end.x, progress),
                    quadratic(junction.y, controlY, end.y, progress));
        }
    }

    private static Path2D branchPath(Point start, Point end) {
        Path2D path = new Path2D.Double();
        path.moveTo(start.x, start.y);
        path.quadTo(start.x + (end.x - start.x) * 0.28,
                start.y - 95, end.x, end.y);
        return path;
    }

    private static void drawRail(Graphics2D g, Path2D path, boolean preview) {
        g.setColor(preview ? new Color(48, 126, 190, 135) : new Color(92, 104, 109));
        g.setStroke(new BasicStroke(preview ? 21 : 23,
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(path);
        g.setColor(preview ? new Color(232, 243, 250, 190) : new Color(220, 231, 233));
        g.setStroke(new BasicStroke(preview ? 10 : 11,
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(path);
        g.setColor(preview ? new Color(48, 126, 190, 150) : new Color(82, 95, 101));
        g.setStroke(new BasicStroke(3, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(path);
    }

    private static void drawTrailer(Graphics2D g, int x, int y,
            SortingPuzzle.Toy toy, int size) {
        drawDoll(g, x, y - 57, toy, size);
        g.setColor(new Color(216, 112, 54));
        g.fillRoundRect(x - 58, y - 12, 116, 30, 9, 9);
        g.setColor(new Color(102, 67, 45));
        g.setStroke(new BasicStroke(4));
        g.drawRoundRect(x - 58, y - 12, 116, 30, 9, 9);
        g.drawLine(x + 58, y + 2, x + 78, y + 2);
        g.setColor(new Color(54, 64, 70));
        g.fillOval(x - 43, y + 9, 25, 25);
        g.fillOval(x + 18, y + 9, 25, 25);
        g.setColor(new Color(190, 207, 211));
        g.fillOval(x - 36, y + 16, 11, 11);
        g.fillOval(x + 25, y + 16, 11, 11);
    }

    private static void drawDoll(Graphics2D graphics, int x, int y,
            SortingPuzzle.Toy toy, int size) {
        if (toy.shape().equals("곰인형")) {
            drawBearDoll(graphics, x, y, colorOf(toy.color()), size);
        } else {
            drawRobotDoll(graphics, x, y, colorOf(toy.color()), size);
        }
    }

    private static void drawBearDoll(Graphics2D graphics, int x, int y,
            Color color, int size) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(x, y);
            Color outline = color.darker().darker();
            g.setStroke(new BasicStroke(Math.max(2.5f, size / 23f),
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(color);
            g.fillOval(-size / 2, -size / 2, size / 3, size / 3);
            g.fillOval(size / 6, -size / 2, size / 3, size / 3);
            g.fillOval(-size / 3, -size / 2, size * 2 / 3, size * 2 / 3);
            g.fillOval(-size / 3, 0, size * 2 / 3, size * 2 / 3);
            g.setColor(outline);
            g.drawOval(-size / 3, -size / 2, size * 2 / 3, size * 2 / 3);
            g.drawOval(-size / 3, 0, size * 2 / 3, size * 2 / 3);
            g.drawLine(-size / 4, size / 7, -size / 2, size / 3);
            g.drawLine(size / 4, size / 7, size / 2, size / 3);
            g.drawLine(-size / 8, size / 2, -size / 5, size * 2 / 3);
            g.drawLine(size / 8, size / 2, size / 5, size * 2 / 3);
            g.setColor(new Color(255, 238, 211));
            g.fillOval(-size / 5, -size / 5, size * 2 / 5, size / 3);
            g.setColor(outline);
            g.fillOval(-size / 8, -size / 3, 6, 6);
            g.fillOval(size / 8 - 6, -size / 3, 6, 6);
            g.fillOval(-4, -size / 8, 8, 7);
        } finally {
            g.dispose();
        }
    }

    private static void drawRobotDoll(Graphics2D graphics, int x, int y,
            Color color, int size) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(x, y);
            Color outline = color.darker().darker();
            g.setStroke(new BasicStroke(Math.max(2.5f, size / 23f),
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(outline);
            g.drawLine(0, -size / 2, 0, -size * 2 / 3);
            g.fillOval(-5, -size * 2 / 3 - 6, 10, 10);
            g.setColor(color);
            g.fillRoundRect(-size / 3, -size / 2, size * 2 / 3,
                    size / 2, 12, 12);
            g.fillRoundRect(-size / 4, 3, size / 2, size / 2, 10, 10);
            g.setColor(outline);
            g.drawRoundRect(-size / 3, -size / 2, size * 2 / 3,
                    size / 2, 12, 12);
            g.drawRoundRect(-size / 4, 3, size / 2, size / 2, 10, 10);
            g.drawLine(-size / 4, size / 7, -size / 2, size / 3);
            g.drawLine(size / 4, size / 7, size / 2, size / 3);
            g.drawLine(-size / 8, size / 2, -size / 6, size * 2 / 3);
            g.drawLine(size / 8, size / 2, size / 6, size * 2 / 3);
            g.setColor(Color.WHITE);
            g.fillOval(-size / 7, -size / 3, 8, 8);
            g.fillOval(size / 7 - 8, -size / 3, 8, 8);
            g.setColor(new Color(251, 205, 82));
            g.fillOval(-5, size / 7, 10, 10);
        } finally {
            g.dispose();
        }
    }

    private static Color colorOf(String color) {
        return switch (color) {
            case "빨강" -> new Color(225, 75, 66);
            case "주황" -> new Color(239, 142, 52);
            case "초록" -> new Color(38, 128, 75);
            case "파랑" -> new Color(62, 132, 205);
            case "보라" -> new Color(137, 91, 185);
            default -> Color.GRAY;
        };
    }

    private static boolean near(Point first, Point second, int radius) {
        long dx = first.x - second.x;
        long dy = first.y - second.y;
        return dx * dx + dy * dy <= (long) radius * radius;
    }

    private static int interpolate(int start, int end, double progress) {
        return (int) Math.round(start + (end - start) * progress);
    }

    private static int quadratic(double start, double control, double end, double progress) {
        double inverse = 1.0 - progress;
        return (int) Math.round(inverse * inverse * start
                + 2 * inverse * progress * control + progress * progress * end);
    }

    private static Graphics2D prepare(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("두뇌교실 · 장난감 분류 공장");
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            SortingGame game = new SortingGame();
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
