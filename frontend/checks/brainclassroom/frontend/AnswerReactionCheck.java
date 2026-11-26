package brainclassroom.frontend;

import brainclassroom.game.DemoPlayback;
import brainclassroom.onboarding.StarterAssessmentService;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicLong;
import javax.imageio.ImageIO;

/** 실제 6개 입력 경로의 정오답·승급·중복 방지와 연출 시간 제외를 함께 검사한다. */
final class AnswerReactionCheck {
    static void verify() {
        for (LearningArea area : LearningArea.catalog()) {
            AtomicLong clock = new AtomicLong();
            var panel = OnboardingPanel.measurementPreview(area.id(), clock::get);
            panel.setSize(1120, 820);
            var service = (StarterAssessmentService) field(panel, "assessment");
            check(DemoPlayback.buttonNamed(panel, "answer-submit") == null, "no submit button");
            check(find(panel, "game-player-cloud") != null, "question cloud: " + area.id());
            for (int question = 0; question < 7; question++) {
                var view = service.current();
                var answers = new ArrayList<>(service.previewInputs());
                boolean wrong = question == 0;
                if (view.phase() == StarterAssessmentService.Phase.MEMORIZE) {
                    clock.addAndGet(2_000_000_000L); panel.refreshPhase();
                }
                if (wrong) {
                    int count = area.id().equals("memory") ? 10 : view.choices().size();
                    int replacement = (answers.getFirst() + 1) % count;
                    while (!area.id().equals("memory") && answers.contains(replacement)) replacement = (replacement + 1) % count;
                    answers.set(0, replacement);
                }
                String prefix = area.id().equals("memory") ? "memory-digit-" : area.id().equals("attention") ? "attention-item-" : "answer-";
                long remaining = service.current().remainingMillis();
                for (int answer : answers) DemoPlayback.buttonNamed(panel, prefix + answer).doClick(0);
                var feedback = service.feedback();
                check(feedback != null && feedback.correct() != wrong, "correct/wrong result: " + area.id());
                check(feedback.promotedLevel() == (question == 2 ? 2 : question == 4 ? 3 : 0), "only real promotion shows level-up");
                check(find(panel, "answer-reaction") != null, "O/X overlay");
                check(service.current().remainingMillis() == remaining, "feedback does not consume test time");
                int responses = service.responses().size();
                DemoPlayback.buttonNamed(panel, prefix + answers.getFirst()).doClick(0);
                check(service.responses().size() == responses, "feedback blocks duplicate input");
                AvatarBadge mascot = (AvatarBadge) find(panel, "game-player-mascot");
                check(mascot.getAccessibleContext().getAccessibleDescription().contains(wrong ? "당황" : "기뻐"), "mascot expression");
                if (question <= 2) save(panel, "reaction-" + area.id() + "-" + question);
                clock.addAndGet(899_000_000L); panel.refreshPhase();
                check(service.current().phase() == StarterAssessmentService.Phase.FEEDBACK, "feedback stays visible for 900ms");
                check(service.current().remainingMillis() == remaining, "clock stays frozen throughout feedback");
                clock.addAndGet(1_000_000L); panel.refreshPhase();
                check(service.feedback() == null && !service.current().id().equals(view.id()), "next question clears feedback");
                if (area.id().equals("memory")) {
                    check(service.current().phase() == StarterAssessmentService.Phase.MEMORIZE, "next memory question gets its presentation time");
                }
            }
            panel.stopPreview();
        }
        System.out.println("Answer reactions OK: six native inputs, wrong/correct/level-up, timing, memory and duplicate protection");
    }

    private static void save(OnboardingPanel panel, String name) {
        ActualGameplayPreview.layoutGameplay(panel);
        var image = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics(); panel.printAll(graphics); graphics.dispose();
        try { ImageIO.write(image, "png", Path.of("build", name + ".png").toFile()); }
        catch (java.io.IOException error) { throw new AssertionError(error); }
    }
    private static java.awt.Component find(java.awt.Container root, String name) {
        if (name.equals(root.getName())) return root;
        for (var child : root.getComponents()) {
            if (name.equals(child.getName())) return child;
            if (child instanceof java.awt.Container container) {
                var found = find(container, name); if (found != null) return found;
            }
        }
        return null;
    }
    private static Object field(Object owner, String name) {
        try { var field = owner.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(owner); }
        catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
