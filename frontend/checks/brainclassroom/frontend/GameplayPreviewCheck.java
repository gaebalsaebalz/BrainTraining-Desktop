package brainclassroom.frontend;

import brainclassroom.game.BrainHammer;
import brainclassroom.game.LiarGame;
import brainclassroom.game.RailGame;
import brainclassroom.game.ReverseMemoryGame;
import brainclassroom.game.SortingGame;
import brainclassroom.game.TreasureGame;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.Timer;

/** 12개 예시가 실제 패널과 같은 픽셀을 그리며 세션과 타이머를 분리하는지 확인한다. */
final class GameplayPreviewCheck {
    private GameplayPreviewCheck() { }

    static void verifyLivePlayback() throws Exception {
        var done = new java.util.concurrent.CompletableFuture<Void>();
        var previews = new java.util.LinkedHashMap<String, ActualGameplayPreview>();
        var originals = new java.util.HashMap<String, JComponent>();
        var counts = new java.util.HashMap<String, Integer>();
        boolean[] mathSelection = {false, false};
        var reactions = new java.util.HashSet<String>();
        var promotions = new java.util.HashSet<String>();
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            for (LearningArea area : LearningArea.catalog()) {
                previews.put("training-" + area.id(), new GameDemoPanel(area.id(), area.trainingGame()));
                previews.put("measurement-" + area.id(), new MeasurementDemoPanel(area));
            }
            previews.put("rotation", new RotationDemoPanel(PlayerMascotPanel.example()));
            previews.forEach((key, preview) -> {
                preview.setSize(ActualGameplayPreview.PLAY_SIZE);
                originals.put(key, preview.gameplayView()); counts.put(key, 0);
            });
            Timer probe = new Timer(100, event -> {
                try {
                    for (var entry : previews.entrySet()) {
                        String key = entry.getKey(); ActualGameplayPreview preview = entry.getValue();
                        if (!preview.isDemoRunning()) continue;
                        brainclassroom.game.AnswerReaction reaction = null;
                        if (preview.gameplayView() instanceof brainclassroom.game.TrainingGamePanel training) {
                            reaction = training.answerReaction();
                        } else if (preview.gameplayView() instanceof OnboardingPanel panel) {
                            var service = (brainclassroom.onboarding.StarterAssessmentService) field(panel, "assessment");
                            var result = service.feedback();
                            if (result != null) reaction = new brainclassroom.game.AnswerReaction(result.correct(), result.promotedLevel());
                        }
                        if (reaction != null) {
                            check(reaction.correct(), "example solves the correct answer");
                            if (reactions.add(key)) save(paint(preview), "demo-reaction-" + key + ".png");
                            if (reaction.promotedLevel() > 0 && promotions.add(key)) save(paint(preview), "demo-level-up-" + key + ".png");
                        }
                        int solved = preview.completedDemoProblems();
                        check(solved <= 3, "네 번째 문제를 풀지 않음: " + key);
                        if (key.equals("measurement-math") && solved == 0
                                && preview.gameplayView() == originals.get(key)) {
                            boolean selected = false;
                            for (int option = 0; option < 4; option++)
                                selected |= ((javax.swing.AbstractButton) find(preview.gameplayView(), "answer-" + option)).isSelected();
                            if (selected && !mathSelection[0]) {
                                mathSelection[0] = true;
                                save(paint(preview), "demo-math-selected.png");
                            } else if (!selected && mathSelection[0] && !mathSelection[1]) {
                                mathSelection[1] = true;
                                save(paint(preview), "demo-math-cancelled.png");
                            }
                        }
                        if (preview.gameplayView() != originals.get(key)) {
                            check(counts.get(key) == 3 && solved == 0,
                                    "정답 세 문제와 다음 문제 전환 후 처음부터 반복: " + key);
                            timersStopped(originals.get(key));
                            preview.stopDemo(); timersStopped(preview.gameplayView());
                            System.out.println("Three-question replay OK: " + key);
                        } else if (solved > counts.get(key)) {
                            counts.put(key, solved);
                            save(paint(preview), "demo-solved-" + solved + "-" + key + ".png");
                        }
                    }
                    if (previews.values().stream().noneMatch(ActualGameplayPreview::isDemoRunning)) {
                        ((Timer) event.getSource()).stop(); done.complete(null);
                    }
                } catch (Throwable failure) {
                    ((Timer) event.getSource()).stop();
                    previews.values().forEach(ActualGameplayPreview::stopDemo);
                    done.completeExceptionally(failure);
                }
            });
            probe.start();
            done.whenComplete((value, failure) -> javax.swing.SwingUtilities.invokeLater(probe::stop));
        });
        try {
            done.get(75, java.util.concurrent.TimeUnit.SECONDS);
            check(mathSelection[0] && mathSelection[1], "둘둘 덧샘 예시에서 실제 선택·취소 후 세 문제 풀이");
            check(reactions.size() == 12 && promotions.size() == 12, "all twelve real previews show praise and level-up");
        }
        finally {
            javax.swing.SwingUtilities.invokeAndWait(() -> previews.values().forEach(ActualGameplayPreview::stopDemo));
            if (!done.isDone()) done.completeExceptionally(new AssertionError("시연 완료 시간 초과: " + counts));
        }
        System.out.println("Live previews OK: 12 games and rotation, three correct problems, replay and timer cleanup");
    }

    static void verify() {
        Map<String, Class<?>> training = Map.of("math", BrainHammer.class, "logic", LiarGame.class,
                "spatial", RailGame.class, "memory", ReverseMemoryGame.class,
                "attention", TreasureGame.class, "flexibility", SortingGame.class);
        BufferedImage sheet = new BufferedImage(1536, 1002, BufferedImage.TYPE_INT_RGB);
        Graphics2D sheetGraphics = sheet.createGraphics();
        sheetGraphics.setColor(Color.WHITE); sheetGraphics.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        int imageIndex = 0;
        try {
            for (LearningArea area : LearningArea.catalog()) {
                for (boolean measurement : new boolean[] {false, true}) {
                    ActualGameplayPreview preview = measurement ? new MeasurementDemoPanel(area)
                            : new GameDemoPanel(area.id(), area.trainingGame());
                    try {
                        JComponent actual = preview.gameplayView();
                        check(actual.getClass() == (measurement
                                        ? OnboardingPanel.class
                                        : training.get(area.id())), "실제 게임 패널 재사용: " + area.id() + "/" + measurement);
                        check(actual.getParent() == null && preview.getComponentCount() == 0,
                                "미리보기는 본 게임의 마우스·키보드 입력을 받지 않음");
                        // 정지한 실제 패널의 화면을 비교해 낙하 애니메이션의 프레임 시간차를 제거한다.
                        preview.stopDemo();
                        BufferedImage expected = paint(actual);
                        if (!measurement) {
                            check(((brainclassroom.game.TrainingGamePanel) actual).theme().equals(AssessmentTheme.forArea(area.id()).shared()),
                                    "학습과 테스트의 분야별 테마 일치");
                            check(find(actual, "training-theme-header").getBackground().equals(brainclassroom.game.GameTheme.HEADER),
                                    "테스트와 같은 크림색 안내 영역");
                            actual.setSize(1000, 760);
                            BufferedImage compact = paint(actual);
                            visibleButtonsFit(actual);
                            Component field = find(actual, "training-theme-playfield");
                            check(field.getWidth() > 500 && field.getHeight() >= 180, "작은 창에도 게임판 공간 확보");
                            save(compact, "themed-training-compact-" + area.id() + ".png");
                            actual.setSize(ActualGameplayPreview.PLAY_SIZE);
                        }
                        preview.setSize(ActualGameplayPreview.PLAY_SIZE);
                        BufferedImage displayed = paint(preview);
                        check(Arrays.equals(pixels(expected), pixels(displayed)), "실제 플레이 화면과 전체 픽셀 일치");
                        String kind = measurement ? "measurement" : "training";
                        save(displayed, "actual-preview-" + kind + "-" + area.id() + ".png");
                        int x = (imageIndex % 4) * 384, y = (imageIndex / 4) * 334;
                        sheetGraphics.setColor(new Color(35, 54, 46));
                        sheetGraphics.setFont(new java.awt.Font(java.awt.Font.DIALOG, java.awt.Font.BOLD, 17));
                        sheetGraphics.drawString((measurement ? "측정 · " : "학습 · ")
                                + (measurement ? area.measurementGame() : area.trainingGame()), x + 12, y + 24);
                        sheetGraphics.drawImage(displayed, x + 4, y + 34, 376, 275, null);
                        imageIndex++;

                        preview.dispatchEvent(new MouseEvent(preview, MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), 0, 150, 150, 1, false, MouseEvent.BUTTON1));
                        check(actual == preview.gameplayView(), "예시 클릭이 실제 회차를 시작하거나 교체하지 않음");
                        preview.startDemo();
                        actual = preview.gameplayView();
                        if (measurement && area.id().equals("memory")) {
                            check(find(actual, "memory-stimulus") != null, "기억 숫자 제시 화면");
                            preview.advancePreview(2_100_000_000L);
                            BufferedImage answerPhase = paint(preview);
                            check(find(actual, "memory-stimulus") == null && find(actual, "memory-input-display") != null,
                                    "실제 기억 문제의 공개에서 입력 화면으로 전환");
                            save(answerPhase, "actual-preview-memory-answer.png");
                        }
                        preview.stopDemo();
                        preview.startDemo();
                        check(actual != preview.gameplayView(), "반복 재생은 별도 세션으로 다시 시작");
                        timersStopped(actual);
                        if (measurement) {
                            Object owner = preview.gameplayView();
                            if (owner instanceof OnboardingPanel) {
                                check(field(owner, "history") == null && field(owner, "classroom") == null,
                                        "측정 예시에는 사용자 결과 저장소가 연결되지 않음");
                            } else {
                                check(field(field(owner, "service"), "repository") == null,
                                        "회전 도형 예시에는 저장소가 연결되지 않음");
                            }
                        }
                        preview.stopDemo();
                        check(!preview.isDemoRunning(), "예시 종료 시 프레임 타이머 정리");
                        timersStopped(preview.gameplayView());
                    } finally { preview.stopDemo(); }
                }
            }
            save(sheet, "actual-previews-all-twelve.png");
            check(imageIndex == 12, "12개 게임 화면 검증 완료");
            LearningArea area = LearningArea.catalog().getFirst();
            var library = new AreaGamesPanel(area, false, new EmbeddedGameLauncher((id, title, view, start, stop) -> { }),
                    null, null, null, () -> { });
            ActualGameplayPreview old = (ActualGameplayPreview) find(library, "game-demo");
            ((javax.swing.AbstractButton) find(library, "library-measurement")).doClick(0);
            check(!old.isDemoRunning(), "학습에서 측정 선택 시 이전 재생 종료");
            ActualGameplayPreview current = (ActualGameplayPreview) find(library, "measurement-demo");
            check(current.isDemoRunning(), "측정 예시도 실제 화면을 재생");
            library.stopPreview();
            check(!current.isDemoRunning(), "목록 이탈 시 측정 예시도 종료");
            System.out.println("Gameplay previews OK: all 12 real panels, exact rendering, memory phase, isolated storage and timer cleanup");
        } finally { sheetGraphics.dispose(); }
    }

    private static Object field(Object owner, String name) {
        try { var field = owner.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(owner); }
        catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static void timersStopped(Container component) {
        if (component.getClass().getName().startsWith("brainclassroom.")) {
            for (var field : component.getClass().getDeclaredFields()) {
                if (field.getType() != Timer.class) continue;
                try {
                    field.setAccessible(true);
                    Timer timer = (Timer) field.get(component);
                    check(timer == null || !timer.isRunning(), "실제 게임 타이머도 종료: " + field.getName());
                } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
            }
        }
        for (Component child : component.getComponents()) if (child instanceof Container container) timersStopped(container);
    }

    private static Component find(Container parent, String name) {
        if (name.equals(parent.getName())) return parent;
        for (Component child : parent.getComponents()) if (child instanceof Container container) {
            Component found = find(container, name); if (found != null) return found;
        }
        return null;
    }

    private static void visibleButtonsFit(Container parent) {
        for (Component child : parent.getComponents()) {
            if (!child.isVisible()) continue;
            if (child instanceof javax.swing.AbstractButton) {
                check(child.getX() >= 0 && child.getY() >= 0
                                && child.getX() + child.getWidth() <= parent.getWidth()
                                && child.getY() + child.getHeight() <= parent.getHeight(),
                        "버튼이 부모 영역 안에 표시됨: " + child.getName());
            } else if (child instanceof Container container && !(child instanceof javax.swing.JComboBox<?>)) {
                visibleButtonsFit(container);
            }
        }
    }

    private static BufferedImage paint(JComponent component) {
        ActualGameplayPreview.layoutGameplay(component);
        BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        component.printAll(g); g.dispose(); return image;
    }

    private static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private static void save(BufferedImage image, String name) {
        try { ImageIO.write(image, "png", Path.of("build", name).toFile()); }
        catch (java.io.IOException error) { throw new AssertionError(error); }
    }

    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
