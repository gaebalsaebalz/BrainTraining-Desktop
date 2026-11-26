package brainclassroom.game;

import brainclassroom.game.LiarPuzzle.DollType;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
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

/** 곰·로봇 인형의 짧은 대사를 비교해 거짓말쟁이를 찾는 논리추론 훈련 화면. */
@SuppressWarnings("serial")
public final class LiarGame extends TrainingGamePanel {
    private static final long serialVersionUID = 1L;
    private static final Color BACKGROUND = GameTheme.forArea("logic").background();
    private static final Color BOARD = GameTheme.forArea("logic").playfield();
    private static final Color INK = GameTheme.INK;
    private static final Color ACCENT = GameTheme.forArea("logic").accent();
    private static final Color CORRECT = new Color(48, 153, 96);
    private static final Color WRONG = new Color(218, 75, 79);
    private final JComboBox<String> level = new ClickFeedback.ComboBox<>(new String[] {
        "쉬움 · 인형 2개", "보통 · 인형 3개", "어려움 · 인형 4개"
    });
    private final JLabel stats = label("정답 0개", 16, true);
    private final JLabel message = label("게임 시작을 눌러 주세요.", 16, true);
    private final JButton start = new ClickFeedback.Button("게임 시작");
    private final JPanel dollsPanel = new JPanel();
    private final List<DollButton> dollButtons = new ArrayList<>();
    private final TimedTrainingSession session;
    private final Random random;
    private final Timer clock = new Timer(100, event -> updateClock());
    private final Timer advance = new Timer(AnswerReaction.DISPLAY_MILLIS, event -> advancePuzzle());

    private LiarPuzzle puzzle;
    private boolean showingResult;
    private int selectedIndex = -1;

    public LiarGame() {
        this(new TimedTrainingSession(), new Random());
    }

    LiarGame(TimedTrainingSession session, Random random) {
        super("logic");
        this.session = Objects.requireNonNull(session);
        this.random = Objects.requireNonNull(random);
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("거짓말쟁이 게임 화면은 EDT에서 생성해야 합니다.");
        }
        setName("liar-game");
        setLayout(new BorderLayout(14, 14));
        setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));
        setBackground(BACKGROUND);
        setPreferredSize(new Dimension(820, 850));
        setMinimumSize(new Dimension(720, 720));
        getAccessibleContext().setAccessibleName("거짓말쟁이 찾기 게임");
        getAccessibleContext().setAccessibleDescription(
                "곰과 로봇 인형의 짧은 말을 비교해 한 거짓말쟁이 인형을 찾는 논리추론 게임");

        JPanel header = new JPanel(new GridLayout(0, 1, 0, 6));
        header.setOpaque(false);
        JLabel title = label("거짓말쟁이 찾기", 30, true);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        header.add(title);
        JLabel instruction = label(
                "한 인형만 거짓말해요. 왼쪽·오른쪽은 같은 줄의 인형 기준이에요.", 17, false);
        instruction.setHorizontalAlignment(SwingConstants.CENTER);
        instruction.setName("liar-instruction");
        instruction.getAccessibleContext().setAccessibleName(instruction.getText());
        header.add(instruction);
        stats.setName("liar-stats");
        stats.setHorizontalAlignment(SwingConstants.CENTER);
        setStatsText(stats.getText());
        header.add(stats);
        add(header, BorderLayout.NORTH);

        JPanel casePanel = new JPanel(new BorderLayout(12, 12));
        casePanel.setOpaque(false);
        casePanel.setBackground(BOARD);
        casePanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JLabel question = label("어느 인형이 거짓말하고 있을까요?", 23, true);
        question.setHorizontalAlignment(SwingConstants.CENTER);
        casePanel.add(question, BorderLayout.NORTH);
        dollsPanel.setName("liar-dolls");
        dollsPanel.setOpaque(false);
        dollsPanel.getAccessibleContext().setAccessibleName("말하는 곰과 로봇 인형 선택지");
        casePanel.add(dollsPanel, BorderLayout.CENTER);
        add(casePanel, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(10, 8));
        footer.setOpaque(false);
        message.setName("liar-message");
        message.setHorizontalAlignment(SwingConstants.CENTER);
        setMessageText(message.getText());
        footer.add(message, BorderLayout.NORTH);
        JPanel controls = new JPanel();
        controls.setOpaque(false);
        level.setName("liar-level");
        level.getAccessibleContext().setAccessibleName("시작 난이도");
        start.setName("liar-start");
        start.setFont(GameFonts.at(16));
        start.getAccessibleContext().setAccessibleName("거짓말쟁이 찾기 시작");
        start.addActionListener(event -> startGame());
        controls.add(level);
        controls.add(start);
        footer.add(controls, BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);

        advance.setRepeats(false);
        newPuzzle(1);
        setDollsEnabled(false);
        applyAssessmentTheme(header, casePanel, footer, message, level, start);
    }

    @Override protected Random demoRandom() { return random; }
    @Override protected Object demoQuestion() { return puzzle; }
    @Override protected int demoCorrectCount() { return session.correctCount(); }
    @Override protected DemoPlayback.Target demoTarget() {
        return !session.isPlaying() || showingResult ? null
                : DemoPlayback.Target.button(dollButtons.get(puzzle.correctIndex()));
    }

    private static JLabel label(String text, int size, boolean bold) {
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
        requireStartRequest(initialLevelIndex);
        stopGame();
        level.setSelectedIndex(initialLevelIndex);
        session.start(initialLevelIndex);
        level.setEnabled(false);
        start.setEnabled(false);
        start.setText("게임 진행 중");
        newPuzzle(session.levelIndex() + 1);
        updateStats();
        clock.start();
    }

    private static void requireStartRequest(int initialLevelIndex) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("거짓말쟁이 게임은 EDT에서 시작해야 합니다.");
        }
        if (initialLevelIndex < 0 || initialLevelIndex > 2) {
            throw new IllegalArgumentException("시작 난이도는 0~2여야 합니다.");
        }
    }

    private void newPuzzle(int puzzleLevel) {
        clearAnswerReaction();
        advance.stop();
        puzzle = new LiarPuzzle(puzzleLevel, random);
        showingResult = false;
        selectedIndex = -1;
        level.setSelectedIndex(puzzleLevel - 1);
        rebuildDolls();
        setMessageText(session.isPlaying()
                ? "말이 맞지 않는 인형을 눌러요." : "게임 시작을 눌러 주세요.");
    }

    private void rebuildDolls() {
        dollsPanel.removeAll();
        dollButtons.clear();
        int count = puzzle.dolls().size();
        int rows = count == 4 ? 2 : 1;
        int columns = count == 4 ? 2 : count;
        dollsPanel.setLayout(new GridLayout(rows, columns, 10, 10));
        for (int index = 0; index < count; index++) {
            DollButton button = new DollButton(index);
            dollButtons.add(button);
            dollsPanel.add(button);
        }
        setDollsEnabled(session.isPlaying() && !showingResult);
        dollsPanel.revalidate();
        dollsPanel.repaint();
    }

    private void choose(int dollIndex) {
        if (!session.isPlaying() || showingResult || expired()) {
            return;
        }
        TimedTrainingSession.AnswerResult result = session.recordAnswer(
                puzzle.isCorrect(dollIndex));
        if (!result.accepted()) {
            showTimeout();
            return;
        }
        selectedIndex = dollIndex;
        showAnswerReaction(result.correct(), result.promoted() ? session.levelIndex() + 1 : 0);
        showingResult = true;
        setDollsEnabled(false);
        level.setSelectedIndex(session.levelIndex());
        if (result.correct()) {
            setMessageText(result.promoted()
                    ? "정답! 다음 단계로 올라가요."
                    : "정답! 거짓말을 찾아냈어요. +" + result.points() + "점");
        } else {
            setMessageText("다시 살펴봐요. 초록 테두리가 정답이에요.");
        }
        updateStats();
        updateDollAccessibility();
        dollsPanel.repaint();
        advance.restart();
    }

    private void advancePuzzle() {
        if (expired() || !showingResult) {
            return;
        }
        newPuzzle(session.levelIndex() + 1);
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
        if (!expired()) {
            updateStats();
        }
    }

    private void updateStats() {
        String levelProgress = session.levelIndex() < TimedTrainingSession.MAX_LEVEL_INDEX
                ? session.levelCorrectCount() + "/" + session.requiredCorrectCount()
                : session.levelCorrectCount() + "회";
        setStatsText("남은 시간 " + session.remainingSeconds() + "초  |  점수 "
                + session.score() + "점  |  정답 " + session.correctCount()
                + "개  |  단계 정답 " + levelProgress + "  |  " + level.getSelectedItem());
    }

    private void showTimeout() {
        stopGame();
        showingResult = false;
        setDollsEnabled(false);
        level.setEnabled(true);
        start.setEnabled(true);
        start.setText("다시 시작");
        setStatsText("시간 종료 · 점수 " + session.score() + "점 · 정답 "
                + session.correctCount() + "개");
        setMessageText(session.durationSeconds() + "초 추리가 끝났어요.");
        updateDollAccessibility();
        dollsPanel.repaint();
        firePropertyChange(TrainingSummary.PROPERTY, null,
                new TrainingSummary(session.correctCount(), "시간 종료", session.score()));
    }

    private void setStatsText(String text) {
        stats.setText(text);
        stats.getAccessibleContext().setAccessibleName(text);
    }

    private void setMessageText(String text) {
        message.setText(text);
        message.getAccessibleContext().setAccessibleName(text);
    }

    private void updateDollAccessibility() {
        for (DollButton button : dollButtons) {
            button.updateAccessibleState();
        }
    }

    private void setDollsEnabled(boolean enabled) {
        for (DollButton button : dollButtons) {
            button.setEnabled(enabled);
        }
    }

    /** 다른 화면으로 이동할 때 제한시간과 다음 문제 타이머를 정리한다. */
    public void stopGame() {
        clearAnswerReaction();
        clock.stop();
        advance.stop();
    }

    private final class DollButton extends ClickFeedback.Button {
        private static final long serialVersionUID = 1L;
        private final int dollIndex;

        private DollButton(int dollIndex) {
            this.dollIndex = dollIndex;
            LiarPuzzle.Doll doll = puzzle.dolls().get(dollIndex);
            setName("liar-doll-" + dollIndex);
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setPreferredSize(new Dimension(180, 360));
            setToolTipText(doll.type().displayName() + ": " + doll.dialogue());
            updateAccessibleState();
            addActionListener(event -> choose(dollIndex));
        }

        private void updateAccessibleState() {
            LiarPuzzle.Doll doll = puzzle.dolls().get(dollIndex);
            String result = "";
            String description = "거짓말쟁이로 선택할 인형";
            if (showingResult && dollIndex == puzzle.correctIndex()) {
                result = ", 정답인 거짓말쟁이 인형";
                description = "정답";
            } else if (showingResult && dollIndex == selectedIndex) {
                result = ", 선택한 오답 인형";
                description = "선택했지만 정답이 아님";
            }
            getAccessibleContext().setAccessibleName(
                    positionName(dollIndex, puzzle.dolls().size()) + " "
                            + doll.type().displayName() + ", " + doll.dialogue() + result);
            getAccessibleContext().setAccessibleDescription(description);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = prepare(graphics);
            try {
                int width = getWidth();
                int height = getHeight();
                int inset = 6;
                g.setColor(new Color(64, 46, 75, 28));
                g.fillRoundRect(inset + 3, inset + 5, width - inset * 2,
                        height - inset * 2, 28, 28);
                g.setColor(isEnabled() ? Color.WHITE : new Color(251, 249, 248));
                g.fillRoundRect(inset, inset, width - inset * 2,
                        height - inset * 2, 28, 28);

                Color border = GameTheme.forArea("logic").surface();
                float borderWidth = 2f;
                if (showingResult && dollIndex == puzzle.correctIndex()) {
                    border = CORRECT;
                    borderWidth = 6f;
                } else if (showingResult && dollIndex == selectedIndex) {
                    border = WRONG;
                    borderWidth = 6f;
                }
                g.setColor(border);
                g.setStroke(new BasicStroke(borderWidth));
                g.drawRoundRect(inset, inset, width - inset * 2,
                        height - inset * 2, 28, 28);

                int bubbleX = inset + 15;
                int bubbleY = inset + 14;
                int bubbleWidth = width - (inset + 15) * 2;
                int bubbleHeight = Math.max(58, Math.min(86, height / 3));
                g.setColor(new Color(249, 242, 212));
                g.fillRoundRect(bubbleX, bubbleY, bubbleWidth, bubbleHeight, 22, 22);
                g.setColor(new Color(213, 184, 102));
                g.setStroke(new BasicStroke(2f));
                g.drawRoundRect(bubbleX, bubbleY, bubbleWidth, bubbleHeight, 22, 22);
                Polygon tail = new Polygon(
                        new int[] {width / 2 - 8, width / 2 + 10, width / 2 + 2},
                        new int[] {bubbleY + bubbleHeight - 1,
                            bubbleY + bubbleHeight - 1, bubbleY + bubbleHeight + 14}, 3);
                g.setColor(new Color(249, 242, 212));
                g.fillPolygon(tail);
                g.setColor(INK);
                drawDialogue(g, puzzle.dolls().get(dollIndex).dialogue(), width / 2,
                        bubbleY + bubbleHeight / 2, bubbleWidth - 14,
                        Math.max(14, Math.min(19, width / 10)));

                int avatarTop = bubbleY + bubbleHeight + 18;
                int availableHeight = height - avatarTop - 16;
                int dollSize = Math.max(58, Math.min(130,
                        Math.min(width * 3 / 4, availableHeight * 2 / 3)));
                int centerX = width / 2;
                int centerY = avatarTop + availableHeight / 2;
                drawDoll(g, centerX, centerY,
                        puzzle.dolls().get(dollIndex).type(), dollSize);

                if (showingResult && (dollIndex == puzzle.correctIndex()
                        || dollIndex == selectedIndex)) {
                    drawResultMark(g, dollIndex == puzzle.correctIndex(), width - 27, 27);
                }
            } finally {
                g.dispose();
            }
        }
    }

    private static String positionName(int dollIndex, int dollCount) {
        if (dollCount == 2) {
            return dollIndex == 0 ? "왼쪽" : "오른쪽";
        }
        if (dollCount == 3) {
            return switch (dollIndex) {
                case 0 -> "왼쪽";
                case 1 -> "가운데";
                default -> "오른쪽";
            };
        }
        return switch (dollIndex) {
            case 0 -> "윗줄 왼쪽";
            case 1 -> "윗줄 오른쪽";
            case 2 -> "아랫줄 왼쪽";
            default -> "아랫줄 오른쪽";
        };
    }

    private static void drawDoll(Graphics2D graphics, int x, int y,
            DollType dollType, int size) {
        if (dollType == DollType.BEAR) {
            drawBearDoll(graphics, x, y, new Color(202, 139, 80), size);
        } else {
            drawRobotDoll(graphics, x, y, new Color(76, 145, 204), size);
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
            int eyeSize = Math.max(5, size / 16);
            g.fillOval(-size / 8, -size / 3, eyeSize, eyeSize);
            g.fillOval(size / 8 - eyeSize, -size / 3, eyeSize, eyeSize);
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
            int eyeSize = Math.max(6, size / 14);
            g.fillOval(-size / 7, -size / 3, eyeSize, eyeSize);
            g.fillOval(size / 7 - eyeSize, -size / 3, eyeSize, eyeSize);
            g.setColor(new Color(251, 205, 82));
            g.fillOval(-5, size / 7, 10, 10);
        } finally {
            g.dispose();
        }
    }

    private static void drawResultMark(Graphics2D g, boolean correct,
            int centerX, int centerY) {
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

    private static Graphics2D prepare(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }

    private static void drawDialogue(Graphics2D g, String dialogue,
            int centerX, int centerY, int maxWidth, int preferredFontSize) {
        int splitIndex = dialogueSplitIndex(dialogue);
        if (splitIndex < 0) {
            centeredFit(g, dialogue, centerX, centerY, maxWidth, preferredFontSize);
            return;
        }
        String firstLine = dialogue.substring(0, splitIndex);
        String secondLine = dialogue.substring(splitIndex + 1);
        centeredFit(g, firstLine, centerX, centerY - 13, maxWidth, preferredFontSize);
        centeredFit(g, secondLine, centerX, centerY + 14, maxWidth, preferredFontSize);
    }

    private static int dialogueSplitIndex(String dialogue) {
        if (dialogue.contains("은 모두 ")) {
            return dialogue.indexOf(" 모두 ");
        }
        int position = dialogue.indexOf(" 인형은 ");
        if (position >= 0) {
            return position + " 인형은".length();
        }
        int everyone = dialogue.indexOf(" 인형이 ");
        return everyone >= 0 ? everyone + " 인형이".length() : -1;
    }

    private static void centeredFit(Graphics2D g, String text,
            int centerX, int centerY, int maxWidth, int preferredFontSize) {
        int fontSize = preferredFontSize;
        FontMetrics metrics;
        do {
            g.setFont(GameFonts.at(fontSize));
            metrics = g.getFontMetrics();
            fontSize--;
        } while (metrics.stringWidth(text) > maxWidth && fontSize >= 10);
        g.drawString(text, centerX - metrics.stringWidth(text) / 2,
                centerY + (metrics.getAscent() - metrics.getDescent()) / 2);
    }

    private static void centered(Graphics2D g, String text,
            int centerX, int centerY, int fontSize) {
        g.setFont(GameFonts.at(fontSize));
        FontMetrics metrics = g.getFontMetrics();
        g.drawString(text, centerX - metrics.stringWidth(text) / 2,
                centerY + (metrics.getAscent() - metrics.getDescent()) / 2);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            LiarGame game = new LiarGame();
            JFrame frame = new JFrame("두뇌교실 · 거짓말쟁이 찾기");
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
