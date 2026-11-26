package brainclassroom.frontend;

import brainclassroom.service.ClassroomService;
import brainclassroom.service.ClassroomService.BestRecord;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.IntConsumer;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingWorker;

/** 왼쪽 네 줄에서 게임을 고르고 오른쪽에서 설명과 미리보기를 확인한다. */
@SuppressWarnings("serial")
final class AreaGamesPanel extends JPanel {
    private final LearningArea area;
    private final GameLauncher launcher;
    private final Runnable measurement;
    private final Runnable rotation;
    private final brainclassroom.onboarding.StudentProfile profile;
    private final ClassroomService records;
    private final String userId;
    private final JLabel trainingBest = Ui.label("최고점수: 불러오는 중…", 16, false);
    private final JLabel measurementBest = Ui.label("최고점수: 불러오는 중…", 16, false);
    private final JLabel rotationBest = Ui.label("최고점수: 불러오는 중…", 16, false);
    private final JPanel preview = Ui.panel(new BorderLayout());
    private final JPanel difficultyOverlay = Ui.panel(new GridBagLayout());
    private final JLayeredPane previewLayers = new JLayeredPane() {
        @Override public Dimension getPreferredSize() { return preview.getPreferredSize(); }
        @Override public Dimension getMinimumSize() { return preview.getMinimumSize(); }
        @Override public void doLayout() {
            preview.setBounds(0, 0, getWidth(), getHeight());
            difficultyOverlay.setBounds(0, 0, getWidth(), getHeight());
        }
    };
    private final JLabel title = Ui.label(" ", 27, true);
    private final WrappingLabel description = new WrappingLabel(" ", 18, false);
    private final JButton play = Ui.button("library-play", "이 게임 하기 →", this::play);
    private final JPanel difficultyRow = Ui.panel(new BorderLayout());
    private final JPanel testDifficultyRow = Ui.panel(new BorderLayout());
    private JPanel openDifficulty;
    private JButton openDifficultySettings;
    private final JLabel status = Ui.label(" ", 15, false);
    private final JButton retry = Ui.button("library-record-retry", "기록 다시 불러오기", this::loadRecords);
    private ActualGameplayPreview demo;
    private enum Selection { TRAINING, TEST, ROTATION }
    private Selection selected = Selection.TRAINING;
    private boolean loading;

    AreaGamesPanel(LearningArea area, boolean measurementFirst, GameLauncher launcher, Runnable measurement,
            ClassroomService records, String userId, Runnable back) {
        this(area, measurementFirst, launcher, measurement, null, records,
                userId == null ? null : new brainclassroom.onboarding.StudentProfile(userId, "연습친구", 9,
                        "선택 안 함", brainclassroom.model.MascotStyle.DEFAULT.encode()), back);
    }

    AreaGamesPanel(LearningArea area, boolean measurementFirst, GameLauncher launcher, Runnable measurement, Runnable rotation,
            ClassroomService records, brainclassroom.onboarding.StudentProfile profile, Runnable back) {
        super(new BorderLayout(24, 24));
        this.area = area; this.launcher = launcher; this.measurement = measurement;
        this.rotation = rotation; this.profile = profile == null ? PlayerMascotPanel.example() : profile;
        this.records = records; this.userId = profile == null ? null : profile.id();
        setName("area-games");
        setBackground(Ui.BACKGROUND);
        Ui.padding(this, 32);
        JPanel header = Ui.panel(new BorderLayout(20, 0));
        header.add(Ui.button("library-back", "← 분야 선택", back), BorderLayout.WEST);
        header.add(Ui.label(area.title() + " · 게임 고르기", 29, true), BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);
        JPanel content = Ui.panel(new BorderLayout(26, 0));
        JPanel games = Ui.panel(new GridLayout(4, 1, 0, 16));
        games.setName("area-game-list");
        games.setPreferredSize(new Dimension(330, 550));
        trainingBest.setName("game-best-training"); measurementBest.setName("game-best-measurement");
        games.add(gameRow("library-training", area.trainingGame(), "학습 게임", trainingBest, () -> select(Selection.TRAINING)));
        games.add(gameRow("library-measurement", area.measurementGame(), measurement == null ? "테스트 게임 · 준비 중" : "테스트에서 했던 게임",
                measurementBest, () -> select(Selection.TEST)));
        rotationBest.setName("game-best-rotation");
        for (int i = 0; i < 2; i++) {
            if (i == 0 && rotation != null) {
                games.add(gameRow("library-rotation", "회전 도형 측정", "추가 측정 게임", rotationBest, () -> select(Selection.ROTATION)));
                continue;
            }
            JButton placeholder = gameRow("library-coming-" + i, "준비 중", "새로운 게임을 준비하고 있어요",
                    Ui.label("최고점수: —", 16, false), () -> { });
            placeholder.setEnabled(false); games.add(placeholder);
        }
        content.add(games, BorderLayout.WEST);
        JPanel details = new JPanel(new BorderLayout(16, 20));
        details.setBackground(Color.WHITE); Ui.padding(details, 24);
        title.setName("library-game-title"); description.setName("library-game-description");
        JPanel words = Ui.panel(new BorderLayout(0, 14));
        words.add(title, BorderLayout.NORTH); words.add(description, BorderLayout.CENTER);
        difficultyOverlay.setName("difficulty-overlay");
        difficultyOverlay.setVisible(false);
        difficultyOverlay.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent event) { closeDifficulty(true); }
        });
        previewLayers.setName("library-preview-layers");
        previewLayers.add(preview, JLayeredPane.DEFAULT_LAYER);
        previewLayers.add(difficultyOverlay, JLayeredPane.POPUP_LAYER);
        registerKeyboardAction(event -> closeDifficulty(true), KeyStroke.getKeyStroke("ESCAPE"),
                WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        details.add(words, BorderLayout.NORTH); details.add(previewLayers, BorderLayout.CENTER);
        play.setPreferredSize(new Dimension(210, 54));
        JPanel startControls = Ui.panel(new BorderLayout(14, 0));
        JPanel difficultySettings = Ui.panel(new BorderLayout());
        difficultySettings.add(difficultyRow, BorderLayout.NORTH);
        difficultySettings.add(testDifficultyRow, BorderLayout.SOUTH);
        startControls.add(difficultySettings, BorderLayout.WEST);
        JPanel launch = Ui.panel(new BorderLayout());
        launch.add(play, BorderLayout.SOUTH);
        startControls.add(launch, BorderLayout.CENTER);
        details.add(startControls, BorderLayout.SOUTH);
        content.add(details, BorderLayout.CENTER); add(content, BorderLayout.CENTER);
        JPanel footer = Ui.panel(new BorderLayout(12, 0));
        status.setName("library-record-status"); footer.add(status, BorderLayout.CENTER);
        retry.setVisible(false); footer.add(retry, BorderLayout.EAST); add(footer, BorderLayout.SOUTH);
        select(measurementFirst ? Selection.TEST : Selection.TRAINING);
        loadRecords();
    }

    void addTrainingDifficultySelector(int levelIndex, IntConsumer onChange) {
        addDifficultySelector("training", difficultyRow, levelIndex, onChange);
    }

    void addTestDifficultySelector(int levelIndex, IntConsumer onChange) {
        addDifficultySelector("test", testDifficultyRow, levelIndex, onChange);
    }

    private void addDifficultySelector(String type, JPanel row, int levelIndex, IntConsumer onChange) {
        String[] names = {"쉬움", "보통", "어려움"};
        JPanel options = new JPanel(new GridLayout(3, 1, 0, 12));
        options.setName(type + "-difficulty-options");
        options.setBackground(new Color(255, 250, 224));
        options.setPreferredSize(new Dimension(250, 230));
        Ui.padding(options, 16);
        options.setVisible(false);
        difficultyOverlay.add(options);
        JButton settings = Ui.button(type + "-difficulty-settings", "난이도 설정 · " + names[levelIndex], () -> { });
        settings.addActionListener(event -> {
            if (openDifficulty == options) {
                closeDifficulty(true);
                return;
            }
            closeDifficulty(false);
            openDifficulty = options;
            openDifficultySettings = settings;
            options.setVisible(true);
            difficultyOverlay.setVisible(true);
            // 예시의 자동 클릭은 선택창 뒤에서도 실행하지 않는다.
            if (demo != null) demo.stopDemo();
            difficultyOverlay.revalidate(); difficultyOverlay.repaint();
            options.getComponent(0).requestFocusInWindow();
        });
        for (int index = 0; index < names.length; index++) {
            int choice = index;
            options.add(Ui.button(type + "-difficulty-" + index, names[index], () -> {
                onChange.accept(choice);
                settings.setText("난이도 설정 · " + names[choice]);
                closeDifficulty(true);
            }));
        }
        row.add(settings, BorderLayout.CENTER);
    }

    private void closeDifficulty(boolean resumePreview) {
        if (openDifficulty == null) return;
        openDifficulty.setVisible(false);
        difficultyOverlay.setVisible(false);
        if (resumePreview) {
            openDifficultySettings.requestFocusInWindow();
            if (demo != null) demo.startDemo();
        }
        openDifficulty = null;
        openDifficultySettings = null;
        previewLayers.repaint();
    }

    private JButton gameRow(String name, String gameName, String type, JLabel best, Runnable action) {
        JButton button = Ui.button(name, "", action);
        button.setBackground(new Color(255, 250, 224));
        button.setLayout(new BorderLayout(8, 8));
        button.setBorder(javax.swing.BorderFactory.createEmptyBorder(20, 20, 20, 20));
        button.add(Ui.label(gameName, 21, true), BorderLayout.NORTH);
        button.add(Ui.label(type, 14, false), BorderLayout.CENTER);
        button.add(best, BorderLayout.SOUTH);
        button.getAccessibleContext().setAccessibleName(gameName + " · " + type);
        return button;
    }

    private void select(Selection choice) {
        stopPreview(); selected = choice; preview.removeAll();
        title.setText(switch (choice) {
            case TRAINING -> area.trainingGame(); case TEST -> area.measurementGame(); case ROTATION -> "회전 도형 측정";
        });
        description.setText("<html>" + Ui.escape(choice == Selection.TRAINING ? area.trainingDescription()
                : choice == Selection.ROTATION ? "기준 도형을 회전한 모양을 고르는 추가 측정 게임이에요." : area.measurementDescription()) + "</html>");
        demo = switch (choice) {
            case TRAINING -> new GameDemoPanel(area.id(), area.trainingGame(), profile);
            case TEST -> new MeasurementDemoPanel(area, profile);
            case ROTATION -> new RotationDemoPanel(profile);
        };
        preview.add(demo, BorderLayout.CENTER);
        boolean available = switch (choice) {
            case TRAINING -> launcher.isAvailable(area.id()); case TEST -> measurement != null; case ROTATION -> rotation != null;
        };
        play.setEnabled(available); play.setText(available ? "이 게임 하기 →" : "아직 준비 중이에요");
        difficultyRow.setVisible(choice == Selection.TRAINING && available);
        testDifficultyRow.setVisible(choice == Selection.TEST && available);
        revalidate(); repaint();
    }

    private void play() {
        if (!play.isEnabled()) return;
        play.setEnabled(false);
        stopPreview();
        switch (selected) {
            case TEST -> { if (measurement != null) measurement.run(); }
            case ROTATION -> { if (rotation != null) rotation.run(); }
            case TRAINING -> { if (launcher.isAvailable(area.id())) launcher.launch(area.id()); }
        }
    }

    void stopPreview() {
        closeDifficulty(false);
        if (demo != null) { demo.stopDemo(); demo = null; }
    }

    private void loadRecords() {
        if (loading) return;
        if (records == null || userId == null) { showRecords(Map.of()); return; }
        loading = true; retry.setEnabled(false); status.setText("최고 기록을 불러오는 중…");
        new SwingWorker<Map<String, BestRecord>, Void>() {
            @Override protected Map<String, BestRecord> doInBackground() throws Exception { return records.bestRecords(userId); }
            @Override protected void done() {
                loading = false;
                try { showRecords(get()); status.setText(" "); retry.setVisible(false); }
                catch (InterruptedException error) { Thread.currentThread().interrupt(); failed(); }
                catch (ExecutionException error) { failed(); }
            }
            private void failed() {
                trainingBest.setText("최고점수: 불러오기 실패"); measurementBest.setText("최고점수: 불러오기 실패"); rotationBest.setText("최고점수: 불러오기 실패");
                status.setText("최고 기록을 불러오지 못했어요. 다시 시도해 주세요."); retry.setEnabled(true); retry.setVisible(true);
            }
        }.execute();
    }

    private void showRecords(Map<String, BestRecord> saved) {
        trainingBest.setText(recordText(saved.get("training:" + area.id())));
        BestRecord current = saved.get("test:" + area.id());
        BestRecord legacy = saved.get("test-legacy:" + area.id());
        measurementBest.setText(current == null && legacy != null
                ? "이전 방식: " + String.format(java.util.Locale.ROOT, "%.0f", legacy.score()) + "점 · 새 기록 없음"
                : recordText(current));
        rotationBest.setText(recordText(saved.get("measurement:spatial")));
    }

    private static String recordText(BestRecord best) {
        if (best == null) return "최고점수: 기록 없음";
        if (best.score() == null) return "점수 미산출 · 최고 정답 " + best.correctCount() + "개";
        return "최고점수: " + String.format(java.util.Locale.ROOT, "%.0f", best.score()) + "점";
    }

    @Override public void doLayout() {
        description.fitWidth(Math.max(200, getWidth() - 470));
        super.doLayout();
    }

    @Override public void removeNotify() { stopPreview(); super.removeNotify(); }
}
