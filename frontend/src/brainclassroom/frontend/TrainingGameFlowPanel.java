package brainclassroom.frontend;

import brainclassroom.game.TrainingSummary;
import brainclassroom.model.LocalTrainingRecord;
import brainclassroom.service.ClassroomService;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/** 공통 카운트다운이 끝나면 선택한 시작 난이도로 학습 게임을 연다. */
@SuppressWarnings("serial")
final class TrainingGameFlowPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final String COUNTDOWN_CARD = "countdown";
    private static final String GAME_CARD = "game";
    private static final String RESULT_CARD = "result";
    private final CardLayout cards = new CardLayout();
    private final JPanel cardHost = new JPanel(cards);
    private final GameCountdownPanel countdown;
    private final IntConsumer startAction;
    private final int initialLevelIndex;
    private final Runnable stopAction;
    private final Runnable nextAreaAction;
    private final Runnable homeAction;
    private final String areaId;
    private final AssessmentTheme theme;
    private boolean gameStarted;
    private boolean stopped;
    private boolean resultShown;
    private ClassroomService records;
    private String userId;

    TrainingGameFlowPanel(String areaId, String title, JComponent gameView,
            IntConsumer startAction, Runnable stopAction) {
        this(areaId, title, gameView, 0, startAction, stopAction, null, null);
    }

    TrainingGameFlowPanel(String areaId, String title, JComponent gameView, int initialLevelIndex,
            IntConsumer startAction, Runnable stopAction, Runnable nextAreaAction, Runnable homeAction) {
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("게임 화면은 EDT에서 생성해야 합니다.");
        }
        if (areaId == null || areaId.isBlank() || title == null || title.isBlank()) {
            throw new IllegalArgumentException("게임 정보가 필요합니다.");
        }
        Objects.requireNonNull(gameView);
        this.areaId = areaId;
        theme = AssessmentTheme.forArea(areaId);
        this.startAction = Objects.requireNonNull(startAction);
        this.initialLevelIndex = initialLevelIndex;
        this.stopAction = Objects.requireNonNull(stopAction);
        this.nextAreaAction = nextAreaAction;
        this.homeAction = homeAction;
        gameView.addPropertyChangeListener(TrainingSummary.PROPERTY, event -> {
            if (event.getNewValue() instanceof TrainingSummary summary) showResult(summary);
        });
        countdown = new GameCountdownPanel(areaId, title, this::startGame);
        setName("training-game-flow");
        setLayout(new BorderLayout());
        setBackground(Ui.BACKGROUND);
        setPreferredSize(new Dimension(1_000, 820));
        getAccessibleContext().setAccessibleName(title + " 카운트다운과 실행");
        cardHost.setOpaque(false);
        cardHost.add(countdown, COUNTDOWN_CARD);
        JPanel gameCard = new JPanel(new BorderLayout());
        gameCard.setName("game-play"); gameCard.setOpaque(false);
        gameCard.add(gameView, BorderLayout.CENTER);
        cardHost.add(gameCard, GAME_CARD);
        add(cardHost, BorderLayout.CENTER);
        cards.show(cardHost, COUNTDOWN_CARD);
        countdown.startCountdown();
    }

    private JPanel themedPanel(java.awt.LayoutManager layout) {
        JPanel panel = new AssessmentBackdropPanel(theme);
        panel.setLayout(layout);
        return panel;
    }

    void advanceCountdown() { countdown.advanceCountdown(); }

    private void startGame() {
        if (stopped || gameStarted) return;
        gameStarted = true;
        cards.show(cardHost, GAME_CARD);
        cardHost.revalidate(); cardHost.repaint();
        startAction.accept(initialLevelIndex);
    }

    void stopFlow() {
        if (stopped) return;
        stopped = true;
        countdown.stopCountdown();
        stopAction.run();
    }

    boolean isGameStarted() { return gameStarted; }

    void setRecordStore(ClassroomService records, String userId) { this.records = records; this.userId = userId; }

    private void showResult(TrainingSummary summary) {
        if (stopped || !gameStarted || resultShown) {
            return;
        }
        resultShown = true;
        countdown.stopCountdown();
        stopAction.run();
        JPanel result = themedPanel(new BorderLayout(16, 24));
        result.setName("training-result");
        result.setBackground(Ui.BACKGROUND);
        result.setBorder(BorderFactory.createEmptyBorder(40, 40, 40, 40));
        result.add(Ui.label("이번 분야의 도전을 마쳤어요", 28, true), BorderLayout.NORTH);
        JPanel summaryPanel = new RoundedPanel(theme.playfield(), 48, new GridLayout(0, 1, 0, 12));
        summaryPanel.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));
        summaryPanel.add(Ui.label("정답 " + summary.correctCount() + "개", 30, true));
        if (summary.score() != null) summaryPanel.add(Ui.label("점수 " + summary.score() + "점", 26, true));
        summaryPanel.add(Ui.label("종료 이유: " + summary.endReason(), 20, false));
        result.add(summaryPanel, BorderLayout.CENTER);
        JPanel actions = Ui.panel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 12, 0));
        if (homeAction != null) {
            actions.add(Ui.button("training-result-home", "나의 교실로", homeAction));
        }
        if (nextAreaAction != null) {
            actions.add(Ui.button("training-result-next", "다음 분야 시작 →", nextAreaAction));
        }
        if (records != null) {
            JLabel storage = Ui.label("게임 기록을 저장하는 중…", 16, false);
            storage.setName("training-storage"); summaryPanel.add(storage);
            JButton retry = Ui.button("training-save-retry", "기록 저장 다시 시도", () -> { });
            retry.setVisible(false);
            var navigation = java.util.Arrays.stream(actions.getComponents()).filter(JButton.class::isInstance)
                    .map(JButton.class::cast).toList();
            actions.add(retry);
            LocalTrainingRecord record = records.prepareTraining(userId, areaId, summary.score(), summary.correctCount(), summary.endReason());
            Runnable save = new Runnable() {
                private boolean busy;
                @Override public void run() {
                    if (busy) return;
                    busy = true; retry.setEnabled(false); navigation.forEach(button -> button.setEnabled(false));
                    firePropertyChange("recordPending", false, true);
                    storage.setText("게임 기록을 저장하는 중…");
                    new SwingWorker<Void, Void>() {
                        @Override protected Void doInBackground() throws Exception { records.saveTraining(record); return null; }
                        @Override protected void done() {
                            busy = false;
                            try {
                                get(); storage.setText("게임 기록을 저장했어요."); retry.setVisible(false);
                                navigation.forEach(button -> button.setEnabled(true));
                                firePropertyChange("recordPending", true, false);
                            } catch (InterruptedException error) { Thread.currentThread().interrupt(); failed(); }
                            catch (ExecutionException error) { failed(); }
                        }
                        private void failed() {
                            storage.setText("기록을 저장하지 못했어요. 다시 시도해 주세요.");
                            retry.setVisible(true); retry.setEnabled(true);
                        }
                    }.execute();
                }
            };
            retry.addActionListener(event -> save.run());
            save.run();
        }
        result.add(actions, BorderLayout.SOUTH);
        cardHost.add(result, RESULT_CARD);
        cards.show(cardHost, RESULT_CARD);
        revalidate();
        repaint();
    }
}
