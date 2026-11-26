package brainclassroom.game;

import java.awt.*;
import java.awt.event.*;
import java.util.Random;
import javax.swing.*;

/** 실행: java -cp out brainclassroom.game.BrainHammer */
@SuppressWarnings("serial")
public final class BrainHammer extends TrainingGamePanel {
    private static final Color BACKGROUND = GameTheme.forArea("math").background();
    private static final Color INK = GameTheme.INK;
    private static final int BLOCK_WIDTH = 200;
    private static final int BLOCK_GAP = 4;
    private static final int MAX_STACK_HEIGHT = 450;
    private static final int BASE_MARGIN = 22;
    private final JComboBox<NumberPuzzle.Difficulty> difficulty =
            new ClickFeedback.ComboBox<>(NumberPuzzle.Difficulty.values());
    private final JLabel goal = label("숫자 망치", 30);
    private final JLabel stats = label("", 16);
    private final JLabel hint = label("", 15);
    private final JButton start = new ClickFeedback.Button("게임 시작");
    private final JButton undo = new ClickFeedback.Button("한 번 되돌리기");
    private final JButton reset = new ClickFeedback.Button("이 문제 다시 풀기");
    private final Tower tower = new Tower();
    private final Random random;
    private final BrainHammerSession session;
    private final Timer clock;
    private final Timer next;
    private NumberPuzzle puzzle;
    private boolean transitioning;
    private boolean completionNotified;

    public BrainHammer() {
        this(new BrainHammerSession(), new Random());
    }

    BrainHammer(BrainHammerSession session, Random random) {
        super("math");
        this.session = java.util.Objects.requireNonNull(session);
        this.random = java.util.Objects.requireNonNull(random);
        setName("brain-hammer-game");
        setLayout(new BorderLayout(12, 12));
        setBackground(BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));
        JPanel header = new JPanel(new GridLayout(0, 1, 0, 8));
        header.setOpaque(false);
        header.add(goal); header.add(stats);
        header.add(label("블록을 클릭해서 제거하세요. 남은 숫자의 합을 목표에 맞추세요!", 14));
        add(header, BorderLayout.NORTH);
        add(tower, BorderLayout.CENTER);
        JPanel footer = new JPanel(new GridLayout(0, 1, 0, 10));
        footer.setOpaque(false);
        footer.add(hint);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        controls.setOpaque(false);
        controls.add(difficulty); controls.add(start); controls.add(undo); controls.add(reset);
        footer.add(controls);
        add(footer, BorderLayout.SOUTH);
        next = new Timer(AnswerReaction.DISPLAY_MILLIS, e -> {
            if (session.isPlaying() && !expired()) {
                if (!session.advancePuzzle()) {
                    expired();
                    return;
                }
                difficulty.setSelectedItem(session.difficulty());
                newPuzzle();
            }
        });
        next.setRepeats(false);
        clock = new Timer(100, e -> { if (!expired()) updateStats(); });
        start.addActionListener(e -> startGame());
        undo.addActionListener(e -> {
            if (canEdit()) { tower.stopAnimation(); puzzle.undo(); refresh(); }
        });
        reset.addActionListener(e -> {
            if (canEdit()) {
                if (!session.resetAttempt()) {
                    expired();
                    return;
                }
                tower.stopAnimation();
                puzzle.reset();
                refresh();
            }
        });
        undo.setEnabled(false); reset.setEnabled(false);
        hint.setText("제한시간 " + BrainHammerSession.START_DURATION_MILLIS / 1_000L + "초 · 쉬움 "
                + BrainHammerSession.pointsFor(NumberPuzzle.Difficulty.EASY) + "점 / 보통 "
                + BrainHammerSession.pointsFor(NumberPuzzle.Difficulty.NORMAL) + "점 / 어려움 "
                + BrainHammerSession.pointsFor(NumberPuzzle.Difficulty.HARD) + "점");
        setPreferredSize(new Dimension(760, 850));
        setMinimumSize(new Dimension(720, 760));
        applyAssessmentTheme(header, tower, footer, hint, difficulty, start);
    }

    @Override protected Random demoRandom() { return random; }
    @Override protected Object demoQuestion() { return puzzle; }
    @Override protected int demoCorrectCount() { return session.correctAnswers(); }
    @Override protected DemoPlayback.Target demoTarget() {
        if (!canEdit()) return null;
        int index = puzzle.solutionRemoval();
        return index < 0 ? null : DemoPlayback.Target.region(tower, () -> tower.bounds(index));
    }

    /** 다른 화면으로 이동할 때 세션의 모든 Swing 타이머와 애니메이션을 정리한다. */
    public void stopGame() {
        clearAnswerReaction();
        clock.stop();
        next.stop();
        tower.stopAnimation();
        tower.feedback.reset();
    }

    private static JLabel label(String text, int size) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(GameFonts.at(size));
        label.setForeground(INK);
        return label;
    }
    private void startGame() {
        startGame(difficulty.getSelectedIndex());
    }

    /** 공통 안내 화면의 카운트다운이 끝난 뒤 선택한 난이도로 시작한다. */
    public void startGame(int levelIndex) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("숫자 망치 게임은 EDT에서 시작해야 합니다.");
        }
        if (levelIndex < 0 || levelIndex >= NumberPuzzle.Difficulty.values().length) {
            throw new IllegalArgumentException("지원하지 않는 시작 난이도입니다: " + levelIndex);
        }
        difficulty.setSelectedIndex(levelIndex);
        next.stop(); clock.stop();
        tower.stopAnimation();
        session.start((NumberPuzzle.Difficulty) difficulty.getSelectedItem());
        completionNotified = false;
        transitioning = false;
        difficulty.setEnabled(false); start.setEnabled(false);
        newPuzzle(); clock.start();
    }
    private void newPuzzle() {
        clearAnswerReaction();
        tower.stopAnimation();
        difficulty.setSelectedItem(session.difficulty());
        puzzle = new NumberPuzzle(session.difficulty(), random);
        transitioning = false;
        undo.setEnabled(true); reset.setEnabled(true);
        refresh();
        tower.beginDrop();
    }
    private boolean expired() {
        session.updateExpiration();
        if (session.isExpired()) {
            clearAnswerReaction();
            transitioning = false;
            clock.stop(); next.stop(); tower.stopAnimation();
            goal.setText("시간 종료!  " + session.score() + "점");
            stats.setText("맞힌 문제 " + session.correctAnswers() + "개 · 남은 시간 0초");
            hint.setText("다른 난이도로 다시 도전해 보세요.");
            difficulty.setEnabled(true); start.setEnabled(true); start.setText("다시 시작");
            undo.setEnabled(false); reset.setEnabled(false); tower.repaint();
            if (!completionNotified) {
                completionNotified = true;
                firePropertyChange(TrainingSummary.PROPERTY, null,
                        new TrainingSummary(session.correctAnswers(), "시간 종료", session.score()));
            }
        }
        return !session.isPlaying();
    }
    private boolean canEdit() {
        return session.isPlaying() && !expired() && !transitioning && !tower.falling;
    }
    private void updateStats() {
        String progress = session.difficulty() == NumberPuzzle.Difficulty.HARD
                ? session.levelCorrectCount() + "개"
                : session.levelCorrectCount() + "/" + session.requiredCorrectCount();
        stats.setText("남은 시간 " + (session.remainingMillis() + 999L) / 1_000L + "초  |  점수 "
                + session.score() + "  |  단계 정답 " + progress + "  |  " + session.difficulty());
    }
    private void refresh() {
        goal.setText("목표 " + puzzle.target());
        hint.setText("망치로 제거할 블록을 클릭하세요.");
        updateStats(); tower.repaint();
    }
    private void hit(int index) {
        if (!canEdit() || puzzle.removed(index)) return;
        tower.beginHit(index);
        completeHit(index);
    }
    private void completeHit(int index) {
        if (!canEdit() || puzzle.removed(index)) return;
        puzzle.remove(index);
        if (puzzle.sum() < puzzle.target()) {
            if (!session.recordFailure()) {
                puzzle.undo();
                expired();
                return;
            }
            transitioning = true;
            undo.setEnabled(false); reset.setEnabled(false);
            refresh();
            showAnswerReaction(false, 0);
            hint.setText(session.difficulty() == NumberPuzzle.Difficulty.EASY
                    ? "실패! 초급에서 새 문제로 다시 도전하세요."
                    : "실패! 한 단계 아래 난이도로 내려갑니다.");
            next.restart();
            return;
        }
        if (puzzle.solved()) {
            var recordedResult = session.recordCorrect();
            if (recordedResult.isEmpty()) {
                puzzle.undo();
                expired();
                return;
            }
            BrainHammerSession.CorrectResult result = recordedResult.orElseThrow();
            showAnswerReaction(true, result.promotesAfterPuzzle() ? session.difficulty().ordinal() + 2 : 0);
            transitioning = true;
            undo.setEnabled(false); reset.setEnabled(false);
            refresh();
            hint.setText(result.promotesAfterPuzzle()
                    ? "단계 정답 2개! +" + result.points() + "점 · 다음 난이도로 올라갑니다."
                    : "정답! +" + result.points() + "점 · 다음 문제로 이동합니다.");
            next.restart();
        } else refresh();
    }

    private final class Tower extends JPanel {
        private final ClickFeedback.Regions feedback = new ClickFeedback.Regions(this, this::targetAt);

        private Rectangle targetAt(Point point) {
            if (puzzle == null || !session.isPlaying() || transitioning || falling) return null;
            for (int i = 0; i < puzzle.size(); i++) {
                Rectangle block = bounds(i);
                if (!puzzle.removed(i) && block.contains(point)) return block;
            }
            return null;
        }

        @Override public void paint(Graphics graphics) {
            super.paint(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            feedback.paint(g);
            g.dispose();
        }
        private final Color[] colors = {new Color(255, 197, 135), new Color(159, 219, 241),
                new Color(188, 224, 160), new Color(213, 190, 244)};
        private final java.util.List<Strike> strikes = new java.util.ArrayList<>();
        private final Timer animation = new Timer(16, e -> animate());
        private boolean falling;
        private long dropStartedMillis;
        void beginDrop() {
            falling = true; dropStartedMillis = System.currentTimeMillis();
            undo.setEnabled(false); reset.setEnabled(false);
            hint.setText("블록이 내려오고 있어요!");
            animation.start(); repaint();
        }
        private double dropProgress(int index) {
            double delayMillis = (puzzle.size() - 1 - index) * 25.0;
            return Math.max(0, Math.min(1,
                    (System.currentTimeMillis() - dropStartedMillis - delayMillis) / 400.0));
        }
        private final class Strike {
            final int index, digit;
            final Rectangle origin;
            final Color color;
            final long startedMillis = System.currentTimeMillis();
            Strike(int index) {
                this.index = index; digit = puzzle.number(index);
                origin = bounds(index); color = blockColor(index);
            }
            double progress() {
                return Math.min(1, (System.currentTimeMillis() - startedMillis) / 180.0);
            }
        }
        void stopAnimation() { animation.stop(); strikes.clear(); falling = false; repaint(); }
        void beginHit(int index) {
            strikes.add(new Strike(index));
            animation.start(); repaint();
        }
        private void animate() {
            if (!session.isPlaying() || expired()) { stopAnimation(); return; }
            strikes.removeIf(strike -> strike.progress() >= 1);
            if (falling && dropProgress(0) >= 1) {
                falling = false;
                undo.setEnabled(true); reset.setEnabled(true);
                refresh();
            }
            if (strikes.isEmpty() && !falling) animation.stop();
            repaint();
        }
        private int layoutHeight() {
            return getHeight() > BASE_MARGIN + 20
                    ? getHeight() : MAX_STACK_HEIGHT + BASE_MARGIN + 20;
        }
        private int blockHeight() {
            int count = puzzle == null ? 1 : Math.max(1, puzzle.size());
            int availableHeight = Math.min(MAX_STACK_HEIGHT,
                    layoutHeight() - BASE_MARGIN - 10);
            int totalGap = BLOCK_GAP * (count - 1);
            int fillHeight = Math.max(1, (availableHeight - totalGap) / count);
            return Math.min(BLOCK_WIDTH, fillHeight);
        }
        private int blockPitch() {
            return blockHeight() + BLOCK_GAP;
        }
        private Color blockColor(int index) {
            java.util.List<Integer> types = new java.util.ArrayList<>();
            for (int i = 0; i < puzzle.size(); i++)
                if (!types.contains(puzzle.number(i))) types.add(puzzle.number(i));
            return colors[types.indexOf(puzzle.number(index))];
        }
        private void drawBlock(Graphics2D g, Rectangle r, int digit, Color color) {
            g.setColor(color);
            g.fillRoundRect(r.x, r.y, r.width, r.height, 14, 14);
            g.setColor(INK); g.setFont(GameFonts.at(24));
            String text = Integer.toString(digit);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(text, r.x + (r.width - fm.stringWidth(text)) / 2,
                    r.y + (r.height - fm.getHeight()) / 2 + fm.getAscent());
        }
        Tower() {
            setOpaque(false);
            MouseAdapter mouse = new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    if (!canEdit()) return;
                    for (int i = 0; i < puzzle.size(); i++) {
                        if (!puzzle.removed(i) && bounds(i).contains(e.getPoint())) { hit(i); break; }
                    }
                }
            };
            addMouseListener(mouse); addMouseMotionListener(mouse);
        }
        private Rectangle bounds(int index) {
            int height = blockHeight();
            int pitch = blockPitch();
            int below = 0;
            for (int i = index + 1; i < puzzle.size(); i++) if (!puzzle.removed(i)) below++;
            double offset = 0;
            if (falling) {
                double t = dropProgress(index);
                offset -= (layoutHeight() + 60) * (1 - t * t);
            }
            for (Strike strike : strikes) {
                if (index < strike.index) {
                    double t = strike.progress();
                    offset -= pitch * (1 - t * t);
                }
            }
            return new Rectangle(getWidth() / 2 - BLOCK_WIDTH / 2,
                    layoutHeight() - BASE_MARGIN - height - below * pitch + (int) offset,
                    BLOCK_WIDTH, height);
        }
        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (puzzle == null) {
                g.setColor(INK); g.setFont(GameFonts.at(24));
                String text = "숫자를 남겨 목표 합을 완성하세요";
                g.drawString(text, (getWidth() - g.getFontMetrics().stringWidth(text)) / 2, getHeight() / 2);
            } else {
                for (int i = 0; i < puzzle.size(); i++) {
                    if (puzzle.removed(i)) continue;
                    Rectangle r = bounds(i);
                    drawBlock(g, r, puzzle.number(i), blockColor(i));
                }
                g.setColor(new Color(164, 174, 199));
                g.fillRoundRect(getWidth() / 2 - 125, getHeight() - 20, 250, 10, 8, 8);
                for (Strike strike : strikes) {
                    double progress = strike.progress();
                    Rectangle r = strike.origin;
                    Rectangle flying = new Rectangle(r);
                    double push = Math.max(0, (progress - 0.2) / 0.8);
                    flying.x += (int) ((getWidth() / 2.0 + 220) * push * push);
                    drawBlock(g, flying, strike.digit, strike.color);
                    double approach = Math.min(1, progress / 0.2);
                    double retreat = Math.max(0, (progress - 0.55) / 0.45);
                    int x = r.x - 36 - (int) (140 * (1 - approach) + 100 * retreat);
                    int y = r.y + r.height / 2;
                    g.setColor(new Color(143, 92, 58));
                    g.fillRoundRect(x - 65, y - 5, 72, 10, 5, 5);
                    g.setColor(new Color(75, 85, 110));
                    g.fillRoundRect(x, y - 22, 36, 44, 8, 8);
                    g.setColor(new Color(192, 206, 229));
                    g.fillRoundRect(x + 25, y - 19, 8, 38, 4, 4);
                }
            }
            g.dispose();
        }
    }
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            UIManager.put("Button.font", GameFonts.at(13));
            UIManager.put("ComboBox.font", GameFonts.at(13));
            BrainHammer game = new BrainHammer();
            JFrame frame = new JFrame("두뇌교실 · 숫자 망치");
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
