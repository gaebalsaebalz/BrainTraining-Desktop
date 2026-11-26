package brainclassroom.game;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;
import javax.swing.*;

@SuppressWarnings("serial")
public final class RailGame extends TrainingGamePanel {
    private final JComboBox<String> level = new ClickFeedback.ComboBox<>(new String[]{"쉬움 · ? 1개", "보통 · ? 2개", "어려움 · ? 3개"});
    private final JLabel message = new JLabel("", SwingConstants.CENTER);
    private final JLabel scoreLabel = new JLabel("정답 0개", SwingConstants.CENTER);
    private final JButton start = new ClickFeedback.Button("게임 시작");
    private final JButton[] choices = new JButton[3];
    private final Board board = new Board();
    private final Random random = new Random();
    private final RailGameSession session;
    private final javax.swing.Timer train = new javax.swing.Timer(16, e -> tick());
    private RailPuzzle puzzle;
    private RailPuzzle.Turn[] answers;
    private int selected;
    private boolean running, showingResult;
    private RailPuzzle.Journey journey;
    private final javax.swing.Timer clock = new javax.swing.Timer(100, e -> updateClock());
    private final javax.swing.Timer advance = new javax.swing.Timer(AnswerReaction.DISPLAY_MILLIS, e -> advancePuzzle());
    private long trainStartedMillis;
    private double trainProgress;

    public RailGame() {
        this(new RailGameSession());
    }

    RailGame(RailGameSession session) {
        super("spatial");
        this.session = java.util.Objects.requireNonNull(session);
        setName("rail-game");
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        setBackground(new Color(243, 247, 240));
        JPanel header = new JPanel(new GridLayout(0, 1, 0, 6)); header.setOpaque(false);
        JLabel title = new JLabel("선로 연결", SwingConstants.CENTER);
        title.setFont(GameFonts.at(28));
        header.add(title);
        header.add(new JLabel("? 타일을 고른 뒤 방향 그림을 누르세요. 모두 채우면 기차가 바로 달립니다.", SwingConstants.CENTER));
        header.add(new JLabel("기차가 있는 입구에서 반대편 가장자리의 출구까지 이어요.  |  숲에는 선로가 없습니다.", SwingConstants.CENTER));
        header.add(scoreLabel); add(header, BorderLayout.NORTH);
        add(board, BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout(0, 10)); footer.setOpaque(false);
        footer.add(message, BorderLayout.NORTH);
        JPanel turnButtons = new JPanel(); turnButtons.setOpaque(false);
        RailPuzzle.Turn[] turns = RailPuzzle.Turn.values();
        for (int i = 0; i < turns.length; i++) {
            RailPuzzle.Turn turn = turns[i];
            choices[i] = new ClickFeedback.Button(new DirectionIcon(turn));
            choices[i].setPreferredSize(new Dimension(105, 76));
            choices[i].setToolTipText(turn.label + " (기차 진행 방향 기준)");
            choices[i].getAccessibleContext().setAccessibleName(turn.label);
            choices[i].addActionListener(e -> choose(turn));
            turnButtons.add(choices[i]);
        }
        footer.add(turnButtons, BorderLayout.CENTER);
        JPanel controls = new JPanel(); controls.setOpaque(false);
        controls.add(level); controls.add(start); footer.add(controls, BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);
        start.addActionListener(e -> startGame());
        advance.setRepeats(false);
        setPreferredSize(new Dimension(780, 850));
        setMinimumSize(new Dimension(720, 760));
        newPuzzle();
        setChoices(false);
        applyAssessmentTheme(header, board, footer, message, level, start);
        message.setText(session.durationSeconds() + "초 동안 도전하세요 · 같은 난이도 "
                + "문제를 " + session.requiredCorrectCount() + "개 맞히면 승급합니다.");
    }
    @Override protected Random demoRandom() { return random; }
    @Override protected Object demoQuestion() { return puzzle; }
    @Override protected int demoCorrectCount() { return session.correctCount(); }
    @Override protected DemoPlayback.Target demoTarget() {
        return !session.isPlaying() || running || showingResult || selected < 0 ? null
                : DemoPlayback.Target.button(choices[puzzle.answer(selected).ordinal()]);
    }

    private void setChoices(boolean enabled) { for (JButton button : choices) button.setEnabled(enabled); }
    private void stopTimers() { train.stop(); clock.stop(); advance.stop(); }
    /** 다른 화면으로 이동할 때 시계, 기차와 다음 문제 타이머를 정리한다. */
    public void stopGame() { clearAnswerReaction(); stopTimers(); board.feedback.reset(); }
    private void startGame() {
        startGame(level.getSelectedIndex());
    }
    /** 공통 준비 화면이 선택한 난이도로 제한시간을 시작한다. */
    public void startGame(int initialLevelIndex) {
        if (!SwingUtilities.isEventDispatchThread())
            throw new IllegalStateException("선로 게임은 EDT에서 시작해야 합니다.");
        if (initialLevelIndex < 0 || initialLevelIndex > 2)
            throw new IllegalArgumentException("시작 난이도는 0~2여야 합니다.");
        stopTimers(); level.setSelectedIndex(initialLevelIndex); session.start(initialLevelIndex);
        level.setEnabled(false); start.setEnabled(false);
        newPuzzle(); updateClock(); clock.start();
    }
    private boolean expired() {
        if (!session.isPlaying()) return true;
        if (!session.expireIfNeeded()) return false;
        showTimeout();
        return true;
    }
    private void showTimeout() {
        clearAnswerReaction();
        running = false; showingResult = false; stopTimers();
        setChoices(false); level.setEnabled(true); start.setEnabled(true); start.setText("다시 시작");
        scoreLabel.setText("시간 종료 · 정답 " + session.correctCount() + "개");
        message.setText(session.durationSeconds() + "초 도전이 끝났습니다."); board.repaint();
        firePropertyChange(TrainingSummary.PROPERTY, null,
                new TrainingSummary(session.correctCount(), "시간 종료"));
    }
    private void updateClock() {
        if (expired()) return;
        scoreLabel.setText("남은 시간 " + session.remainingSeconds() + "초  |  정답 "
                + session.correctCount() + "개  |  단계 정답 " + session.levelCorrectCount()
                + (session.levelIndex() < 2 ? "/" + session.requiredCorrectCount() : "개")
                + "  |  " + level.getSelectedItem());
    }
    private void newPuzzle() {
        clearAnswerReaction();
        train.stop(); advance.stop(); running = false; showingResult = false; trainProgress = 0; journey = null;
        puzzle = new RailPuzzle(level.getSelectedIndex() + 1, random);
        answers = new RailPuzzle.Turn[9]; selected = -1;
        for (int cell : puzzle.path) if (puzzle.hidden[cell]) { selected = cell; break; }
        setChoices(session.isPlaying());
        message.setText("화살표는 아래에서 위로 진입하는 기차 기준입니다. ?를 채우세요."); board.repaint();
    }
    private void choose(RailPuzzle.Turn turn) {
        if (expired() || running || showingResult || selected < 0) return;
        answers[selected] = turn;
        for (int cell : puzzle.path) if (puzzle.hidden[cell] && answers[cell] == null) {
            selected = cell; message.setText("선로를 놓았어요. 다음 ?에 들어갈 방향을 골라 주세요."); board.repaint(); return;
        }
        journey = puzzle.trace(answers);
        running = true; setChoices(false); selected = -1;
        message.setText("기차가 선택한 선로를 따라 달립니다.");
        trainStartedMillis = System.currentTimeMillis(); train.start(); board.repaint();
    }
    private double journeyLength() {
        double length = 0;
        for (int i = 1; i < journey.points().size(); i++) {
            var a = journey.points().get(i - 1); var b = journey.points().get(i);
            length += Math.hypot(a.x() - b.x(), a.y() - b.y());
        }
        return length;
    }
    private void tick() {
        if (expired() || !running) return;
        trainProgress = Math.min(1, (System.currentTimeMillis() - trainStartedMillis)
                / (Math.max(0.3, journeyLength()) * 280.0));
        if (trainProgress >= 1) {
            train.stop(); running = false; showingResult = true;
            if (!session.recordAnswer(journey.success())) {
                showTimeout();
                return;
            }
            message.setText(journey.success() ? "도착!" : "선로가 막혔어요!");
            showAnswerReaction(journey.success(), journey.success() && session.levelIndex() < 2
                    && session.levelCorrectCount() >= session.requiredCorrectCount() ? session.levelIndex() + 2 : 0);
            updateClock();
            if (session.isPlaying()) {
                advance.restart();
            }
        }
        board.repaint();
    }
    private void advancePuzzle() {
        if (expired() || !showingResult) return;
        RailGameSession.PromotionResult promotion = session.promoteIfReady();
        if (promotion == RailGameSession.PromotionResult.EXPIRED) {
            showTimeout();
            return;
        }
        if (promotion == RailGameSession.PromotionResult.PROMOTED) {
            level.setSelectedIndex(session.levelIndex());
        }
        newPuzzle(); updateClock();
    }
    private static final class DirectionIcon implements Icon {
        private final RailPuzzle.Turn turn;
        DirectionIcon(RailPuzzle.Turn turn) { this.turn = turn; }
        public int getIconWidth() { return 72; }
        public int getIconHeight() { return 58; }
        public void paintIcon(Component c, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create(); g.translate(x, y);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(c.isEnabled() ? new Color(42, 100, 168) : Color.GRAY);
            g.setStroke(new BasicStroke(7, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D arrow = new Path2D.Double(); arrow.moveTo(36, 51); arrow.lineTo(36, 24);
            if (turn == RailPuzzle.Turn.STRAIGHT) {
                arrow.lineTo(36, 7); g.draw(arrow);
                g.fillPolygon(new int[]{36, 24, 48}, new int[]{2, 18, 18}, 3);
            } else {
                int tip = turn == RailPuzzle.Turn.LEFT ? 7 : 65;
                arrow.lineTo(tip, 24); g.draw(arrow);
                int base = turn == RailPuzzle.Turn.LEFT ? 20 : 52;
                g.fillPolygon(new int[]{tip, base, base}, new int[]{24, 12, 36}, 3);
            }
            g.dispose();
        }
    }
    private final class Board extends JPanel {
        private final ClickFeedback.Regions feedback = new ClickFeedback.Regions(this, point -> {
            if (puzzle == null || !session.isPlaying() || running || showingResult) return null;
            for (int i = 0; i < 9; i++) {
                Shape tile = tileShape(i);
                if (puzzle.hidden[i] && tile.contains(point)) return tile.getBounds();
            }
            return null;
        });

        @Override public void paint(Graphics graphics) {
            super.paint(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            feedback.paint(g);
            g.dispose();
        }
        Board() {
            setOpaque(false);
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    if (expired() || running || showingResult) return;
                    for (int i = 0; i < 9; i++) if (puzzle.hidden[i] && tileShape(i).contains(e.getPoint())) {
                        selected = i; message.setText("기차 진행 방향 기준으로 좌회전 · 직진 · 우회전 중 골라 주세요."); repaint(); break;
                    }
                }
            });
        }
        private int unit() { return Math.max(35, Math.min((getWidth() - 150) / 6, (getHeight() - 120) / 3)); }
        private AffineTransform projection() {
            double cx = getWidth() / 2.0, cy = getHeight() / 2.0;
            return new AffineTransform(1, 0.5, -1, 0.5, cy, cy - 0.5 * (cx + cy));
        }
        private Shape tileShape(int cell) { return projection().createTransformedShape(tile(cell)); }
        private Point2D screen(Point2D point) { return projection().transform(point, null); }
        private void uprightText(Graphics2D g, String text, double x, double y) {
            Point2D p = screen(new Point2D.Double(x, y));
            Graphics2D overlay = (Graphics2D) g.create();
            try { overlay.transform(projection().createInverse()); }
            catch (NoninvertibleTransformException ex) { throw new IllegalStateException(ex); }
            centered(overlay, text, p.getX(), p.getY()); overlay.dispose();
        }
        private void drawTree(Graphics2D g, double x, double y) {
            Point2D p = screen(new Point2D.Double(x, y));
            Graphics2D tree = (Graphics2D) g.create();
            try { tree.transform(projection().createInverse()); }
            catch (NoninvertibleTransformException ex) { throw new IllegalStateException(ex); }
            tree.translate(p.getX(), p.getY());
            tree.setColor(new Color(40, 75, 46, 45)); tree.fillOval(-23, -5, 46, 15);
            tree.setColor(new Color(116, 86, 53)); tree.fillRect(-4, -18, 8, 23);
            tree.setColor(new Color(42, 107, 68));
            tree.fillPolygon(new int[]{0, -24, 24}, new int[]{-55, -10, -10}, 3);
            tree.setColor(new Color(63, 141, 83));
            tree.fillPolygon(new int[]{0, -19, 19}, new int[]{-65, -28, -28}, 3);
            tree.dispose();
        }
        private Rectangle tile(int cell) {
            int u = unit();
            return new Rectangle((getWidth() - 3 * u) / 2 + cell % 3 * u, (getHeight() - 3 * u) / 2 + cell / 3 * u, u, u);
        }
        private Point2D.Double edge(int cell, int side) {
            Rectangle r = tile(cell); double x = r.getCenterX(), y = r.getCenterY();
            double d = r.width / 2.0;
            return new Point2D.Double(x + (side == 1 ? d : side == 3 ? -d : 0), y + (side == 2 ? d : side == 0 ? -d : 0));
        }
        private void drawRail(Graphics2D g, Shape rail) {
            g.setStroke(new BasicStroke(17, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(103, 90, 76)); g.draw(rail);
            g.setStroke(new BasicStroke(8, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(208, 211, 211)); g.draw(rail);
        }
        private void centered(Graphics2D g, String text, double x, double y) {
            FontMetrics fm = g.getFontMetrics();
            g.drawString(text, (float) (x - fm.stringWidth(text) / 2.0), (float) (y + (fm.getAscent() - fm.getDescent()) / 2.0));
        }
        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            AffineTransform screenTransform = g.getTransform();
            // 타일 옆면과 그림자는 화면의 수직 방향으로 두께를 준다.
            for (int i = 0; i < 9; i++) {
                Shape top = tileShape(i);
                g.setColor(new Color(54, 69, 56, 25));
                g.fill(AffineTransform.getTranslateInstance(0, 18).createTransformedShape(top));
                for (int depth = 12; depth >= 1; depth--) {
                    g.setColor(puzzle.entry[i] < 0 ? new Color(112, 147, 94) : new Color(166, 148, 117));
                    g.fill(AffineTransform.getTranslateInstance(0, depth).createTransformedShape(top));
                }
            }
            g.transform(projection());
            for (int i = 0; i < 9; i++) {
                Rectangle r = tile(i);
                boolean masked = puzzle.hidden[i] && answers[i] == null;
                g.setColor(puzzle.entry[i] < 0 ? new Color(185, 215, 170) : masked ? new Color(255, 231, 174) : new Color(237, 227, 203));
                g.fillRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4);
                if (masked) {
                    g.setColor(new Color(110, 80, 39)); g.setFont(GameFonts.at(34));
                    uprightText(g, "?", r.getCenterX(), r.getCenterY());
                    g.setFont(GameFonts.at(16));

                } else if (puzzle.entry[i] >= 0) {
                    Point2D a = edge(i, puzzle.entry[i]), b = edge(i, puzzle.chosenExit(i, answers));
                    Path2D rail = new Path2D.Double(); rail.moveTo(a.getX(), a.getY());
                    rail.lineTo(r.getCenterX(), r.getCenterY()); rail.lineTo(b.getX(), b.getY());
                    drawRail(g, rail);
                }
            }
            for (int depth = 0; depth <= 4; depth++) for (int i = 0; i < 9; i++) {
                if (i / 3 + i % 3 == depth && puzzle.entry[i] < 0) {
                    Rectangle r = tile(i);
                    Graphics2D decoration = (Graphics2D) g.create();
                    // 나무는 자기 바닥 타일 안에서만 그려 선로·선택 칸을 가리지 않는다.
                    decoration.clip(new Rectangle(r.x + 4, r.y + 4, r.width - 8, r.height - 8));
                    drawTree(decoration, r.getCenterX(), r.getCenterY());
                    decoration.dispose();
                }
            }
            java.util.List<Point2D.Double> points = new ArrayList<>();
            if (journey == null) {
                // 입구에 대기하며, 출발 직후에도 같은 지점에서 보드 안으로 달린다.
                points.add(edge(puzzle.start, puzzle.startSide));
                Rectangle startTile = tile(puzzle.start);
                points.add(new Point2D.Double(startTile.getCenterX(), startTile.getCenterY()));
            } else {
                int u = unit();
                for (RailPuzzle.Position p : journey.points())
                    points.add(new Point2D.Double((getWidth() - 3 * u) / 2 + p.x() * u,
                            (getHeight() - 3 * u) / 2 + p.y() * u));
            }
            double total = 0;
            for (int i = 1; i < points.size(); i++) total += points.get(i - 1).distance(points.get(i));
            double distance = trainProgress * total;
            int idx = 0;
            while (idx < points.size() - 2 && distance > points.get(idx).distance(points.get(idx + 1))) {
                distance -= points.get(idx).distance(points.get(idx + 1)); idx++;
            }
            Point2D a = points.get(idx), b = points.get(idx + 1);
            double t = Math.min(1, distance / Math.max(0.001, a.distance(b)));
            double x = a.getX() + (b.getX() - a.getX()) * t, y = a.getY() + (b.getY() - a.getY()) * t;
            AffineTransform original = g.getTransform();
            g.translate(x, y); g.rotate(Math.atan2(b.getY() - a.getY(), b.getX() - a.getX()));
            g.setColor(new Color(34, 47, 65)); g.fillRoundRect(-19, -13, 38, 26, 8, 8);
            g.setTransform(original);
            g.translate(x - 10, y - 10); g.rotate(Math.atan2(b.getY() - a.getY(), b.getX() - a.getX()));
            g.setColor(new Color(64, 104, 155)); g.fillRoundRect(-16, -12, 32, 24, 8, 8);
            g.setColor(new Color(255, 217, 104)); g.fillRect(5, -8, 7, 16);
            g.setColor(Color.WHITE); g.fillRect(-8, -7, 8, 14);
            g.setTransform(screenTransform);
            g.dispose();
        }
    }
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            for (String key : new String[]{"Label.font", "Button.font", "ComboBox.font"})
                UIManager.put(key, GameFonts.at(14));
            RailGame game = new RailGame();
            JFrame frame = new JFrame("두뇌교실 · 선로 연결");
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.setContentPane(game);
            frame.addWindowListener(new WindowAdapter() {
                @Override public void windowClosed(WindowEvent event) { game.stopGame(); }
            });
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
