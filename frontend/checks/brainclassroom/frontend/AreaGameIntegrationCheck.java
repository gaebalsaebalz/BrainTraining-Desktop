package brainclassroom.frontend;

import brainclassroom.model.AreaGameRecord;
import brainclassroom.model.MascotStyle;
import brainclassroom.model.StarterAssessmentRecord;
import brainclassroom.model.StudentCard;
import brainclassroom.model.SessionStatus.Storage.FileRepository;
import brainclassroom.model.SessionStatus.Storage.TextFileRepository;
import brainclassroom.onboarding.StarterAssessmentService;
import brainclassroom.onboarding.StarterAssessmentStore;
import brainclassroom.onboarding.StudentProfile;
import brainclassroom.service.ClassroomService;
import brainclassroom.service.UserService;
import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

/** 메인의 여섯 테스트 게임, 실제 입력·완료·취소·저장 재시도와 플레이어 표시를 검증한다. */
final class AreaGameIntegrationCheck {
    private AreaGameIntegrationCheck() { }

    static void verify() throws Exception {
        Path directory = Files.createTempDirectory("area-game-check-");
        var disk = new TextFileRepository(directory);
        var users = new UserService(disk);
        var user = users.prepareRegistration("도전친구", 3);
        String avatar = "mascot-v2|yellow|parted|beret|round";
        users.saveStudent(new StudentCard(user, 2, 9, "선택 안 함", avatar));
        var profile = new StudentProfile(user.getUserId(), user.getName(), 9, "선택 안 함", avatar);
        var baseline = new StarterAssessmentRecord("baseline", profile.id(), Instant.now(),
                LearningArea.catalog().stream().map(area -> new StarterAssessmentRecord.Area(
                        area.id(), area.title(), 1, 2, 1000, 1, 10)).toList());
        disk.saveStarterAssessment(baseline);
        AtomicInteger saves = new AtomicInteger();
        var repository = (FileRepository) Proxy.newProxyInstance(FileRepository.class.getClassLoader(),
                new Class<?>[] {FileRepository.class}, (proxy, method, args) -> {
                    check(!SwingUtilities.isEventDispatchThread(), "game storage runs off EDT");
                    try {
                        Object value = method.invoke(disk, args);
                        if (method.getName().equals("saveAreaGameRecord") && saves.incrementAndGet() == 1)
                            throw new IOException("Simulated failure after committing the game result");
                        return value;
                    } catch (InvocationTargetException error) { throw error.getCause(); }
                });
        AtomicLong clock = new AtomicLong();
        AtomicInteger sessionsCreated = new AtomicInteger();
        var classroom = new ClassroomService(repository);
        OnboardingPanel app = onEdt(() -> new OnboardingPanel(
                () -> { sessionsCreated.incrementAndGet(); return new StarterAssessmentService(clock::get, new Random(42)); },
                null, user, null,
                profile, () -> { }, new StarterAssessmentStore(repository), true, classroom));
        waitFor(() -> app.getName().equals("page-home"));
        for (LearningArea area : LearningArea.catalog()) {
            int chosenLevel = area.id().equals("memory") ? 2 : LearningArea.catalog().indexOf(area) % 3;
            String chosenName = List.of("쉬움", "보통", "어려움").get(chosenLevel);
            onEdt(() -> {
                click(app, "area-" + area.id()); click(app, "library-measurement");
                check(button(app, "library-play").isEnabled(), "test game is available: " + area.id());
                var settingsPreview = (ActualGameplayPreview) find(app, "measurement-demo");
                openDifficultyOverlay(app, "test", settingsPreview);
                check(find(app, "test-difficulty-options").isVisible() && !settingsPreview.isDemoRunning(),
                        "test difficulty settings pause automatic preview input");
                if (area.id().equals("math")) render(app, "test-game-difficulty-settings.png");
                click(app, "test-difficulty-" + chosenLevel);
                check(!find(app, "test-difficulty-options").isVisible() && settingsPreview.isDemoRunning(),
                        "choosing a difficulty closes settings and resumes preview");
                click(app, "library-training");
                check(button(app, "training-difficulty-settings").getText().contains("쉬움"),
                        "test difficulty does not change training difficulty");
                var trainingPreview = (ActualGameplayPreview) find(app, "game-demo");
                openDifficultyOverlay(app, "training", trainingPreview);
                if (area.id().equals("math")) render(app, "training-game-difficulty-settings.png");
                click(app, "training-difficulty-2");
                check(!find(app, "difficulty-overlay").isVisible() && trainingPreview.isDemoRunning()
                                && button(app, "training-difficulty-settings").getText().contains("어려움"),
                        "training selection uses the same overlay and resumes preview");
                click(app, "training-difficulty-settings");
                click(app, "training-difficulty-settings");
                check(!find(app, "difficulty-overlay").isVisible() && trainingPreview.isDemoRunning(),
                        "settings button also dismisses the overlay without changing difficulty");
                click(app, "training-difficulty-settings");
                click(app, "training-difficulty-0");
                click(app, "training-difficulty-settings");
                click(app, "library-measurement");
                check(!find(app, "difficulty-overlay").isVisible() && !trainingPreview.isDemoRunning(),
                        "switching games closes settings and stops the old preview");
                check(button(app, "test-difficulty-settings").getText().contains(chosenName),
                        "test difficulty survives switching game types");
                var preview = (ActualGameplayPreview) find(app, "measurement-demo");
                verifyMascot(preview.gameplayView(), avatar);
                int before = sessionsCreated.get();
                var play = button(app, "library-play");
                play.doClick(0); play.doClick(0);
                var countdown = (GameCountdownPanel) find(app, "game-countdown-page");
                check(countdown != null && countdown.isCountdownRunning() && !preview.isDemoRunning(),
                        "all test games stop previews and immediately count down: " + area.id());
                for (int value = 3; value >= 1; value--) {
                    check(((JLabel) find(app, "game-countdown")).getText().equals(Integer.toString(value))
                                    && field(app, "assessment") == null && sessionsCreated.get() == before,
                            "test countdown has no session, question or running game clock: " + value);
                    clock.addAndGet(1_000_000_000L);
                    countdown.advanceCountdown();
                }
                countdown.advanceCountdown();
                check(find(app, "area-game-" + area.id()) != null, "only chosen test area is launched");
                StarterAssessmentService service = (StarterAssessmentService) field(app, "assessment");
                check(service.current().areaId().equals(area.id()) && sessionsCreated.get() == before + 1
                                && service.current().difficulty() == chosenLevel + 1
                                && service.current().remainingMillis() == 30_000 && !countdown.isCountdownRunning(),
                        "one new test session starts at the selected difficulty with full time after countdown");
                if (area.id().equals("memory")) {
                    check(service.current().phase() == StarterAssessmentService.Phase.MEMORIZE,
                            "memory presentation starts after countdown");
                    clock.addAndGet(1_999_000_000L);
                    check(service.current().phase() == StarterAssessmentService.Phase.MEMORIZE,
                            "countdown does not consume the two-second memory presentation");
                }
                render(app, "player-test-" + area.id() + ".png");
                verifyMascot(app, avatar);
                answer(app, service, clock);
                check(find(app, "answer-reaction") != null, "native test inputs show answer feedback");
                clock.addAndGet(StarterAssessmentService.ANSWER_FEEDBACK_MILLIS * 1_000_000L);
                app.refreshPhase();
                check(service.responses().size() == 1 && service.responses().getFirst().correct(),
                        "native inputs auto-submit one correct answer: " + area.id());
                check(service.current().score() >= 100 && ((JLabel) find(app, "assessment-score")).getText().equals(service.current().finalScore() + "점"),
                        "live score displays the converted accumulated answer points");
                String liveScore = ((JLabel) find(app, "assessment-score")).getText();
                clock.addAndGet(30_000_000_000L); app.refreshPhase();
                check(service.isComplete() && find(app, "area-game-result") != null,
                        "one area ends with its own result instead of advancing to another area");
                check(service.areaSummary().result().attemptedCount() == 1, "result contains only this run");
                check(find(app, "area-game-result") instanceof ChalkboardPanel, "single-area assessment result uses chalkboard theme");
                check(liveScore.equals(service.areaSummary().result().finalScore() + "점"), "live and final scores match");
                render(app, "player-test-result-" + area.id() + ".png");
                check(((JLabel) find(app, "area-game-final-score")).getText().equals(
                        "최종 점수 " + service.areaSummary().result().finalScore() + "점"),
                        "single-area result displays the converted final score");
                try { service.result(); throw new AssertionError("single area must not produce a six-area record"); }
                catch (IllegalStateException expected) { }
                return null;
            });
            if (area.id().equals("math")) {
                waitFor(() -> button(app, "area-game-save-retry").isVisible()
                        && button(app, "area-game-save-retry").isEnabled());
                onEdt(() -> {
                    check(!button(app, "area-game-library").isEnabled(), "failed save is visible before navigation");
                    click(app, "area-game-save-retry"); return null;
                });
            }
            waitFor(() -> button(app, "area-game-library").isEnabled());
            var stored = disk.loadAreaGameRecords(profile.id());
            var saved = stored.stream().filter(record -> record.result().areaId().equals(area.id())).findFirst().orElseThrow();
            check(saved.result().correctCount() == 1 && saved.result().reachedDifficulty() == chosenLevel + 1,
                    "real score and difficulty saved for selected player and area");
            onEdt(() -> {
                render(app, "area-game-result-" + area.id() + ".png");
                // Replaying a completed game and leaving it must not save an unfinished run.
                click(app, "area-game-again");
                check(find(app, "area-game-result") == null, "old result removed on replay");
                var replayCountdown = (GameCountdownPanel) find(app, "game-countdown-page");
                replayCountdown.advanceCountdown(); replayCountdown.advanceCountdown(); replayCountdown.advanceCountdown();
                check(((StarterAssessmentService) field(app, "assessment")).current().difficulty() == chosenLevel + 1,
                        "replaying uses the same starting difficulty");
                click(app, "area-game-back");
                check(button(app, "test-difficulty-settings").getText().contains(chosenName),
                        "returning to the library preserves the selected difficulty");
                click(app, "library-play");
                var cancelled = (GameCountdownPanel) find(app, "game-countdown-page");
                int before = sessionsCreated.get();
                click(app, "area-game-back");
                cancelled.advanceCountdown(); cancelled.advanceCountdown(); cancelled.advanceCountdown();
                check(!cancelled.isCountdownRunning() && sessionsCreated.get() == before
                                && field(app, "assessment") == null && app.getName().equals("page-library"),
                        "leaving a test countdown cancels its session and late timer events");
                return null;
            });
            waitFor(() -> ((JLabel) find(app, "game-best-measurement")).getText().contains("점")
                    && !((JLabel) find(app, "game-best-measurement")).getText().contains("불러오는"));
            onEdt(() -> {
                check(((JLabel) find(app, "game-best-measurement")).getText().equals(
                        "최고점수: " + Math.max(baseline.areas().stream()
                                .filter(value -> value.areaId().equals(area.id())).findFirst().orElseThrow().finalScore(),
                                saved.result().finalScore()) + "점"), "library refreshes the converted best score");
                click(app, "library-back"); return null;
            });
            check(disk.loadAreaGameRecords(profile.id()).equals(stored), "cancelled replay never adds a result");
        }
        check(disk.loadAreaGameRecords(profile.id()).size() == 6 && saves.get() == 7,
                "six completions; retry after commit is idempotent");
        check(disk.loadStarterAssessments(profile.id()).equals(List.of(baseline)), "full starter graph is unchanged");

        for (LearningArea area : LearningArea.catalog()) onEdt(() -> {
            click(app, "area-" + area.id()); click(app, "library-training");
            var preview = (ActualGameplayPreview) find(app, "game-demo");
            var play = button(app, "library-play");
            play.doClick(0); play.doClick(0);
            var flow = (TrainingGameFlowPanel) find(app, "training-game-flow");
            check(!preview.isDemoRunning() && find(flow, "game-ready") == null && find(flow, "game-guide") == null,
                    "all training games skip preparation after one play click: " + area.id());
            for (int value = 3; value >= 1; value--) {
                check(((JLabel) find(flow, "game-countdown")).getText().equals(Integer.toString(value))
                                && !flow.isGameStarted(), "training countdown: " + value);
                flow.advanceCountdown();
            }
            check(flow.isGameStarted(), "training game starts after 1: " + area.id());
            var game = (JComponent) ((Container) find(app, "game-play")).getComponent(0);
            render(app, "player-training-" + area.id() + ".png"); verifyMascot(game, avatar);
            click(app, "game-back");
            click(app, "area-" + area.id()); click(app, "library-play");
            var cancelled = (TrainingGameFlowPanel) find(app, "training-game-flow");
            var countdown = (GameCountdownPanel) find(cancelled, "game-countdown-page");
            click(app, "game-back");
            cancelled.advanceCountdown(); cancelled.advanceCountdown(); cancelled.advanceCountdown();
            check(!cancelled.isGameStarted() && !countdown.isCountdownRunning(),
                    "leaving a training countdown cancels its start: " + area.id());
            return null;
        });
        var reopened = new TextFileRepository(directory);
        check(reopened.loadAreaGameRecords(profile.id()).equals(disk.loadAreaGameRecords(profile.id())), "game records survive restart");
        check(new ClassroomService(reopened).bestRecords(profile.id()).keySet().containsAll(
                LearningArea.catalog().stream().map(area -> "test:" + area.id()).toList()), "all six best scores survive restart");
        var other = users.createUser("다른친구", 3);
        check(new ClassroomService(reopened).bestRecords(other.getUserId()).isEmpty(), "per-player score isolation");
        AreaGameRecord first = reopened.loadAreaGameRecords(profile.id()).getFirst();
        try {
            reopened.saveAreaGameRecord(new AreaGameRecord(first.id(), other.getUserId(), first.completedAt(), first.result()));
            throw new AssertionError("conflicting completion ID accepted");
        } catch (IOException expected) { }
        System.out.println("Area games OK: six real test inputs, single-area completion, replay/cancel, retry, restart, isolated scores and 12 player mascots");
    }

    @SuppressWarnings("unchecked")
    private static void answer(OnboardingPanel app, StarterAssessmentService service, AtomicLong clock) throws Exception {
        var view = service.current();
        if (view.areaId().equals("memory")) {
            List<Integer> digits = java.util.regex.Pattern.compile("[0-9]").matcher(view.stimulus()).results()
                    .map(match -> Integer.parseInt(match.group())).toList();
            clock.addAndGet(2_100_000_000L); app.refreshPhase();
            for (int digit : digits) click(app, "memory-digit-" + digit);
        } else {
            // Test-only access: the public question view deliberately has no answer key.
            List<Integer> answers = (List<Integer>) field(field(service, "task"), "correctIndices");
            for (int index = 0; index < answers.size(); index++) {
                click(app, (view.areaId().equals("attention") ? "attention-item-" : "answer-") + answers.get(index));
                check(service.responses().size() == (index == answers.size() - 1 ? 1 : 0), "only the final required choice submits");
            }
        }
    }

    private static void verifyMascot(JComponent game, String avatar) throws Exception {
        ActualGameplayPreview.layoutGameplay(game);
        var badge = (AvatarBadge) find(game, "game-player-mascot");
        check(badge != null && field(badge, "style").equals(MascotStyle.fromAvatar(avatar)), "saved clothes, hair, hat and glasses displayed");
        var point = SwingUtilities.convertPoint(badge, 0, 0, game);
        check(badge.getWidth() >= 100 && badge.getHeight() >= 130 && point.x < game.getWidth() / 3
                && point.y + badge.getHeight() > game.getHeight() * .75, "player mascot is visible at bottom left");
    }

    private static void openDifficultyOverlay(JComponent app, String type, ActualGameplayPreview preview) {
        app.setSize(1220, 940);
        ActualGameplayPreview.layoutGameplay(app);
        var originalBounds = SwingUtilities.convertRectangle(preview.getParent(), preview.getBounds(), app);
        click(app, type + "-difficulty-settings");
        ActualGameplayPreview.layoutGameplay(app);
        check(originalBounds.equals(SwingUtilities.convertRectangle(preview.getParent(), preview.getBounds(), app)),
                "opening difficulty settings does not move or shrink the preview");
        check(!preview.isDemoRunning(), "overlay pauses the preview");
        var layers = (JComponent) find(app, "library-preview-layers");
        for (int width : new int[] {1120, 1220}) {
            app.setSize(width, width == 1120 ? 900 : 940);
            ActualGameplayPreview.layoutGameplay(app);
            var previewBounds = SwingUtilities.convertRectangle(preview.getParent(), preview.getBounds(), layers);
            int previousBottom = -1;
            for (int level = 0; level < 3; level++) {
                var choice = button(app, type + "-difficulty-" + level);
                var bounds = SwingUtilities.convertRectangle(choice.getParent(), choice.getBounds(), layers);
                check(choice.getText().equals(List.of("쉬움", "보통", "어려움").get(level))
                                && bounds.y > previousBottom && bounds.width >= 200 && bounds.height >= 48
                                && previewBounds.contains(bounds),
                        "three usable difficulty buttons appear top to bottom inside the preview");
                check(SwingUtilities.getDeepestComponentAt(layers, bounds.x + bounds.width / 2,
                                bounds.y + bounds.height / 2) == choice,
                        "difficulty buttons receive clicks in front of the game preview");
                previousBottom = bounds.y + bounds.height;
            }
        }
    }

    private static void render(JComponent app, String file) throws IOException {
        app.setSize(1220, 940); ActualGameplayPreview.layoutGameplay(app);
        var image = new BufferedImage(1220, 940, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics(); app.printAll(graphics); graphics.dispose();
        javax.imageio.ImageIO.write(image, "png", Path.of("build", file).toFile());
    }
    private static Object field(Object owner, String name) throws Exception {
        var field = owner.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(owner);
    }
    private static Component find(Component root, String name) {
        if (name.equals(root.getName())) return root;
        if (root instanceof Container container) for (Component child : container.getComponents()) {
            Component match = find(child, name); if (match != null) return match;
        }
        return null;
    }
    private static AbstractButton button(Component root, String name) {
        var button = (AbstractButton) find(root, name); check(button != null, "missing button " + name); return button;
    }
    private static void click(Component root, String name) { button(root, name).doClick(0); }
    private static void waitFor(Callable<Boolean> condition) throws Exception {
        long deadline = System.nanoTime() + 5_000_000_000L;
        while (!onEdt(condition)) { check(System.nanoTime() < deadline, "timed out waiting for UI"); Thread.sleep(25); }
    }
    private static <T> T onEdt(Callable<T> action) throws Exception {
        var task = new FutureTask<>(action); SwingUtilities.invokeAndWait(task); return task.get();
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
