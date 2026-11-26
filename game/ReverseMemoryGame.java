package brainclassroom.game;

import brainclassroom.game.ReverseMemoryPuzzle.MemoryIcon;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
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

/** 잠깐 본 악기·동물 아이콘을 오른쪽부터 입력하는 기억력 훈련 화면. */
@SuppressWarnings("serial")
public final class ReverseMemoryGame extends TrainingGamePanel {
    private static final long serialVersionUID = 1L;
    private static final Color BACKGROUND = GameTheme.forArea("memory").background();
    private static final Color INK = GameTheme.INK;
    private static final Color ACCENT = new Color(117, 81, 190);
    private final JComboBox<String> level = new ClickFeedback.ComboBox<>(new String[] {
        "쉬움 · 3칸/2종", "보통 · 4칸/3종", "어려움 · 6칸/4종"
    });
    private final JLabel stats = new JLabel("정답 0개", SwingConstants.CENTER);
    private final JLabel message = new JLabel(
            "게임 시작을 눌러 주세요.", SwingConstants.CENTER);
    private final JButton start = new ClickFeedback.Button("게임 시작");
    private final JButton clear = new ClickFeedback.Button("처음부터");
    private final JButton backspace = new ClickFeedback.Button("← 하나 지우기");
    private final JButton[] choiceButtons = new JButton[6];
    private final JPanel choicesPanel = new JPanel();
    private final MemoryBoard board = new MemoryBoard();
    private final Random random;
    private final TimedTrainingSession session;
    private final List<MemoryIcon> entered = new ArrayList<>();
    private final Timer clock = new Timer(100, event -> updateClock());
    private final Timer presentation = new Timer(1_000, event -> advancePresentation());
    private final Timer advance = new Timer(AnswerReaction.DISPLAY_MILLIS, event -> advancePuzzle());

    private ReverseMemoryPuzzle puzzle;
    private boolean presenting;
    private boolean showingResult;
    private int revealedIconCount;

    public ReverseMemoryGame() {
        this(new TimedTrainingSession(), new Random());
    }

    ReverseMemoryGame(TimedTrainingSession session, Random random) {
        super("memory");
        this.session = Objects.requireNonNull(session);
        this.random = Objects.requireNonNull(random);
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException(
                    "기억 게임 화면은 EDT에서 생성해야 합니다.");
        }
        presentation.setRepeats(true);
        advance.setRepeats(false);
        setName("reverse-memory-game");
        getAccessibleContext().setAccessibleName("거꾸로 기억하기 게임");
        getAccessibleContext().setAccessibleDescription(
                "잠깐 제시된 악기와 동물 아이콘을 오른쪽부터 입력하는 기억력 훈련");
        setLayout(new BorderLayout(16, 16));
        setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));
        setBackground(BACKGROUND);
        setPreferredSize(new Dimension(780, 850));
        setMinimumSize(new Dimension(720, 760));

        JPanel header = new JPanel(new GridLayout(0, 1, 0, 6));
        header.setOpaque(false);
        JLabel title = label("거꾸로 기억하기", 30, true);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        header.add(title);
        JLabel instruction = label(
                "아이콘을 보고, 사라지면 오른쪽부터 거꾸로 눌러요", 17, false);
        instruction.setHorizontalAlignment(SwingConstants.CENTER);
        header.add(instruction);
        stats.setFont(GameFonts.at(16));
        stats.setForeground(INK);
        stats.setName("reverse-memory-stats");
        stats.getAccessibleContext().setAccessibleName("기억 게임 진행 정보");
        header.add(stats);
        add(header, BorderLayout.NORTH);

        add(board, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(10, 10));
        footer.setOpaque(false);
        message.setFont(GameFonts.at(16));
        message.setForeground(INK);
        message.setName("reverse-memory-message");
        message.getAccessibleContext().setAccessibleName("기억 게임 안내");
        footer.add(message, BorderLayout.NORTH);

        choicesPanel.setName("reverse-memory-choices");
        choicesPanel.setLayout(new GridLayout(1, 4, 14, 10));
        choicesPanel.setOpaque(false);
        for (int index = 0; index < choiceButtons.length; index++) {
            JButton button = new ClickFeedback.Button();
            button.setName("reverse-memory-choice-" + index);
            button.setBackground(new Color(255, 253, 247));
            button.setPreferredSize(new Dimension(120, 82));
            button.setFocusPainted(false);
            final int choiceIndex = index;
            button.addActionListener(event -> addIcon(
                    puzzle.choices().get(choiceIndex)));
            choiceButtons[index] = button;
            choicesPanel.add(button);
        }
        footer.add(choicesPanel, BorderLayout.CENTER);

        JPanel controls = new JPanel();
        controls.setOpaque(false);
        clear.setName("reverse-memory-clear");
        backspace.setName("reverse-memory-backspace");
        start.setName("reverse-memory-start");
        level.setName("reverse-memory-level");
        clear.getAccessibleContext().setAccessibleName("입력한 아이콘 모두 지우기");
        backspace.getAccessibleContext().setAccessibleName("마지막 아이콘 하나 지우기");
        start.getAccessibleContext().setAccessibleName("거꾸로 기억하기 시작");
        level.getAccessibleContext().setAccessibleName("시작 난이도 선택");
        clear.addActionListener(event -> clearInput());
        backspace.addActionListener(event -> backspace());
        start.addActionListener(event -> startGame());
        controls.add(clear);
        controls.add(backspace);
        controls.add(level);
        controls.add(start);
        footer.add(controls, BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);

        puzzle = new ReverseMemoryPuzzle(1, random);
        updateChoiceButtons();
        presenting = true;
        revealedIconCount = 0;
        setInputEnabled(false);
        board.updateDescription();
        board.repaint();
        applyAssessmentTheme(header, board, footer, message, level, start);
    }

    @Override protected Random demoRandom() { return random; }
    @Override protected Object demoQuestion() { return puzzle; }
    @Override protected int demoCorrectCount() { return session.correctCount(); }
    @Override protected DemoPlayback.Target demoTarget() {
        if (!canInput()) return null;
        int index = puzzle.choices().indexOf(puzzle.answer().get(entered.size()));
        return DemoPlayback.Target.button(choiceButtons[index]);
    }

    private static JLabel label(String text, int size, boolean bold) {
        JLabel label = new JLabel(text);
        label.setFont(GameFonts.at(size));
        label.setForeground(INK);
        return label;
    }

    private static String iconNames(List<MemoryIcon> memoryIcons) {
        return memoryIcons.stream().map(MemoryIcon::displayName).toList().toString();
    }

    private void startGame() {
        startGame(level.getSelectedIndex());
    }

    /** 공통 준비 화면이 선택한 난이도로 제한시간을 시작한다. */
    public void startGame(int initialLevelIndex) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("기억 게임은 EDT에서 시작해야 합니다.");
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

    private void newPuzzle() {
        clearAnswerReaction();
        presentation.stop();
        advance.stop();
        entered.clear();
        presenting = true;
        showingResult = false;
        puzzle = new ReverseMemoryPuzzle(session.levelIndex() + 1, random);
        revealedIconCount = 1;
        updateChoiceButtons();
        setInputEnabled(false);
        message.setText("왼쪽부터 나타나는 아이콘을 차례대로 기억해요.");
        board.updateDescription();
        board.repaint();
        presentation.restart();
    }

    private void advancePresentation() {
        if (expired() || !presenting || showingResult) {
            presentation.stop();
            return;
        }
        if (revealedIconCount < puzzle.sequence().size()) {
            revealedIconCount++;
            board.updateDescription();
            board.repaint();
            return;
        }
        hideSequence();
    }

    private void hideSequence() {
        if (expired() || !presenting || showingResult) {
            return;
        }
        presentation.stop();
        presenting = false;
        message.setText("오른쪽 끝 아이콘부터 거꾸로 눌러요.");
        setInputEnabled(true);
        board.updateDescription();
        board.repaint();
    }

    private void addIcon(MemoryIcon memoryIcon) {
        if (!canInput() || entered.size() >= puzzle.answer().size()) {
            return;
        }
        if (!puzzle.choices().contains(memoryIcon)) {
            throw new IllegalArgumentException("현재 선택지에 없는 아이콘입니다.");
        }
        entered.add(memoryIcon);
        board.updateDescription();
        board.repaint();
        if (entered.size() == puzzle.answer().size()) {
            submitAnswer();
            return;
        }
        updateInputControls();
    }

    private void clearInput() {
        if (!canInput() || entered.isEmpty()) {
            return;
        }
        entered.clear();
        updateInputControls();
        board.updateDescription();
        board.repaint();
    }

    private void backspace() {
        if (!canInput() || entered.isEmpty()) {
            return;
        }
        entered.removeLast();
        updateInputControls();
        board.updateDescription();
        board.repaint();
    }

    private void submitAnswer() {
        if (!canInput() || entered.size() != puzzle.answer().size()) {
            return;
        }
        TimedTrainingSession.AnswerResult result = session.recordAnswer(puzzle.matches(entered));
        if (!result.accepted()) {
            showTimeout();
            return;
        }
        showingResult = true;
        setInputEnabled(false);
        showAnswerReaction(result.correct(), result.promoted() ? session.levelIndex() + 1 : 0);
        if (result.correct()) {
            message.setText(result.promoted()
                    ? "정답! 다음 단계로 올라가요."
                    : "정답! 거꾸로 잘 기억했어요. +" + result.points() + "점");
        } else {
            message.setText("순서가 달라요. 다음 아이콘으로 다시 도전해요.");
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

    private boolean canInput() {
        return session.isPlaying() && !presenting && !showingResult;
    }

    private void setInputEnabled(boolean enabled) {
        int choiceCount = puzzle == null ? 0 : puzzle.choices().size();
        for (int index = 0; index < choiceButtons.length; index++) {
            JButton button = choiceButtons[index];
            button.setEnabled(enabled && index < choiceCount);
        }
        clear.setEnabled(enabled && !entered.isEmpty());
        backspace.setEnabled(enabled && !entered.isEmpty());
    }

    private void updateInputControls() {
        boolean enabled = canInput();
        clear.setEnabled(enabled && !entered.isEmpty());
        backspace.setEnabled(enabled && !entered.isEmpty());
        for (int index = 0; index < choiceButtons.length; index++) {
            choiceButtons[index].setEnabled(enabled
                    && index < puzzle.choices().size()
                    && entered.size() < puzzle.answer().size());
        }
    }

    private void updateChoiceButtons() {
        int choiceCount = puzzle.choices().size();
        int rows = choiceCount == 6 ? 2 : 1;
        int columns = choiceCount == 6 ? 3 : 4;
        choicesPanel.removeAll();
        choicesPanel.setLayout(new GridLayout(rows, columns, 14, 10));
        for (int index = 0; index < choiceButtons.length; index++) {
            JButton button = choiceButtons[index];
            boolean visible = index < choiceCount;
            button.setVisible(visible);
            if (!visible) {
                button.setIcon(null);
                button.setToolTipText(null);
                button.setEnabled(false);
                continue;
            }
            MemoryIcon memoryIcon = puzzle.choices().get(index);
            button.setIcon(MemoryIconPainter.swingIcon(memoryIcon, 60));
            button.setToolTipText(memoryIcon.displayName());
            button.getAccessibleContext().setAccessibleName(
                    "선택지 " + (index + 1) + ", " + memoryIcon.displayName());
            choicesPanel.add(button);
        }
        choicesPanel.revalidate();
        choicesPanel.repaint();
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
        presenting = false;
        showingResult = false;
        revealedIconCount = 0;
        setInputEnabled(false);
        level.setEnabled(true);
        start.setEnabled(true);
        start.setText("다시 시작");
        stats.setText("시간 종료 · 점수 " + session.score() + "점 · 정답 "
                + session.correctCount() + "개");
        message.setText(session.durationSeconds() + "초 도전이 끝났습니다.");
        board.updateDescription();
        board.repaint();
        firePropertyChange(TrainingSummary.PROPERTY, null,
                new TrainingSummary(session.correctCount(), "시간 종료", session.score()));
    }

    private void stopTimers() {
        clock.stop();
        presentation.stop();
        advance.stop();
    }

    /** 다른 화면으로 이동할 때 사용하는 모든 타이머를 정리한다. */
    public void stopGame() {
        clearAnswerReaction();
        stopTimers();
    }

    private final class MemoryBoard extends JPanel {
        private static final long serialVersionUID = 1L;

        private MemoryBoard() {
            setName("reverse-memory-board");
            setOpaque(false);
            setPreferredSize(new Dimension(710, 380));
            getAccessibleContext().setAccessibleName("거꾸로 기억하기 아이콘판");
            updateDescription();
        }

        private void updateDescription() {
            if (puzzle == null) {
                return;
            }
            String description;
            if (presenting) {
                description = "왼쪽부터 나타난 기억할 아이콘 "
                        + iconNames(puzzle.sequence().subList(0, revealedIconCount));
            } else if (showingResult) {
                description = "오른쪽부터 누른 아이콘 " + iconNames(entered);
            } else {
                description = "오른쪽에서 왼쪽으로 입력한 아이콘 " + entered.size()
                        + "개, 총 " + puzzle.answer().size() + "개";
            }
            getAccessibleContext().setAccessibleDescription(description);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                int width = getWidth();
                int height = getHeight();
                g.setColor(GameTheme.forArea("memory").playfield());
                g.fillRoundRect(8, 8, width - 16, height - 16, 36, 36);
                g.setColor(GameTheme.forArea("memory").surface());
                g.setStroke(new BasicStroke(3));
                g.drawRoundRect(9, 9, width - 18, height - 18, 36, 36);

                int count = puzzle == null ? 3 : puzzle.sequence().size();
                int tileSize = Math.max(54, Math.min(82, (width - 90) / count - 12));
                int gap = tileSize + 14;
                int startX = width / 2 - (count - 1) * gap / 2;
                int centerY = height / 2 + 18;
                for (int index = 0; index < count; index++) {
                    int x = startX + index * gap;
                    MemoryIcon memoryIcon = null;
                    int inputOrder = -1;
                    if (presenting && puzzle != null && index < revealedIconCount) {
                        memoryIcon = puzzle.sequence().get(index);
                    } else {
                        int enteredIndex = count - 1 - index;
                        if (enteredIndex >= 0 && enteredIndex < entered.size()) {
                            memoryIcon = entered.get(enteredIndex);
                            inputOrder = enteredIndex;
                        }
                    }
                    boolean nextInput = !presenting && !showingResult
                            && index == count - 1 - entered.size();
                    g.setColor(memoryIcon == null
                            ? new Color(215, 207, 231) : new Color(255, 253, 247));
                    g.fillRoundRect(x - tileSize / 2, centerY - tileSize / 2,
                            tileSize, tileSize, 22, 22);
                    g.setColor(nextInput ? new Color(235, 166, 42)
                            : new Color(174, 158, 207));
                    g.setStroke(new BasicStroke(nextInput ? 5 : 2));
                    g.drawRoundRect(x - tileSize / 2, centerY - tileSize / 2,
                            tileSize, tileSize, 22, 22);
                    if (memoryIcon != null) {
                        MemoryIconPainter.paint(g, memoryIcon, x, centerY, tileSize - 14);
                    } else {
                        g.setColor(Color.WHITE);
                        g.setFont(GameFonts.at(Math.max(28, tileSize / 2)));
                        g.drawString("·", x - g.getFontMetrics().stringWidth("·") / 2,
                                centerY + g.getFontMetrics().getAscent() / 3);
                    }
                    if (inputOrder >= 0) {
                        int badgeY = centerY + tileSize / 2 + 22;
                        g.setColor(ACCENT);
                        g.fillOval(x - 12, badgeY - 12, 24, 24);
                        g.setColor(Color.WHITE);
                        g.setFont(GameFonts.at(13));
                        String orderText = Integer.toString(inputOrder + 1);
                        g.drawString(orderText,
                                x - g.getFontMetrics().stringWidth(orderText) / 2,
                                badgeY + 5);
                    }
                }
                g.setColor(INK);
                g.setFont(GameFonts.at(22));
                String caption = presenting ? "눈으로 기억해요"
                        : showingResult ? "오른쪽부터 누른 순서"
                                : "오른쪽에서 왼쪽으로 입력해요  ←";
                int captionWidth = g.getFontMetrics().stringWidth(caption);
                g.drawString(caption, (width - captionWidth) / 2, 78);
            } finally {
                g.dispose();
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ReverseMemoryGame game = new ReverseMemoryGame();
            JFrame frame = new JFrame("두뇌교실 · 거꾸로 기억하기");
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
