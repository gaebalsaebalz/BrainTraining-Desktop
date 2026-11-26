package brainclassroom.frontend;

import brainclassroom.model.AreaGameRecord;
import brainclassroom.model.ActivityType;
import brainclassroom.model.AssessmentScoreMethod;
import brainclassroom.model.SessionStatus;
import brainclassroom.model.SessionStatus.Storage.TextFileRepository;
import brainclassroom.model.SessionStatus.Storage.KnowledgeAreaAssignment;
import brainclassroom.model.SessionStatus.Storage.KnowledgeResult;
import brainclassroom.model.SessionStatus.Storage.ScoreStatus;
import brainclassroom.model.StarterAssessmentRecord;
import brainclassroom.onboarding.StarterAssessmentStore;
import brainclassroom.service.ClassroomService;
import brainclassroom.service.PracticeService;
import brainclassroom.service.UserService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

/** 디스크의 기존 10필드 기록과 새 점수 방식의 왕복·척도 분리를 확인한다. */
final class ScoreStorageCheck {
    private ScoreStorageCheck() { }

    static void verify() throws Exception {
        Path directory = Files.createTempDirectory("score-storage-check-");
        var disk = new TextFileRepository(directory);
        var player = new UserService(disk).createUser("점수친구", 3);
        String userId = player.getUserId();
        Instant before = Instant.now().minusSeconds(60);
        var legacyAreas = LearningArea.catalog().stream().map(area -> new StarterAssessmentRecord.Area(
                area.id(), area.title(), 6, 7, 6000, 3, 100, AssessmentScoreMethod.LEGACY_PERCENT)).toList();
        var legacy = new StarterAssessmentRecord("old-test", userId, before, legacyAreas);
        disk.saveStarterAssessment(legacy);
        disk.saveAreaGameRecord(new AreaGameRecord("old-game", userId, before, legacyAreas.getFirst()));
        // Exact older on-disk schema, before a score-method field existed.
        for (String file : List.of("starter-assessments.txt", "area-game-results.txt")) {
            Path path = directory.resolve(file);
            Files.writeString(path, Files.readString(path).replace("\tLEGACY_PERCENT", ""));
        }
        var oldResult = new StarterAssessmentStore(new TextFileRepository(directory)).latest(userId).orElseThrow();
        check(oldResult.usesLegacyScores() && oldResult.maximumScore() == 100, "old scores preserved and marked, never fabricated into new points");
        check(oldResult.recommendedAreas().isEmpty(), "legacy tied scores have no distinct weakest area");
        var best = new ClassroomService(disk).bestRecords(userId);
        check(best.containsKey("test-legacy:math") && !best.containsKey("test:math"), "old best is separate from new cumulative scale");
        var currentAreas = LearningArea.catalog().stream().map(area -> new StarterAssessmentRecord.Area(
                area.id(), area.title(), 20, 21, 8000, 3, 7320)).toList();
        var current = new StarterAssessmentRecord("new-test", userId, Instant.now(), currentAreas);
        disk.saveStarterAssessment(current); disk.saveStarterAssessment(current);
        var game = new AreaGameRecord("new-game", userId, Instant.now(), new StarterAssessmentRecord.Area(
                "math", "수학능력", 30, 31, 9000, 3, 11890));
        disk.saveAreaGameRecord(game); disk.saveAreaGameRecord(game);
        var reopened = new TextFileRepository(directory);
        check(reopened.loadStarterAssessments(userId).equals(List.of(legacy, current)), "old and new full tests survive restart without duplicates");
        check(reopened.loadAreaGameRecords(userId).size() == 2 && reopened.loadAreaGameRecords(userId).getLast().equals(game),
                "uncapped single-area points survive restart and retry");
        var restored = new StarterAssessmentStore(reopened).latest(userId).orElseThrow();
        check(!restored.usesLegacyScores() && restored.maximumScore() == 2440
                && restored.areas().stream().allMatch(area -> area.score() == 7320),
                "restart preserves raw points and restores the converted graph maximum");
        check(restored.areas().stream().map(area -> area.finalScore()).toList()
                .equals(List.of(2440, 1830, 608, 2440, 732, 407)), "all six restored scores use their area ratio");
        check(restored.recommendedAreas().stream().map(StarterAssessmentRecord.Area::areaId).toList()
                .equals(List.of("flexibility")), "latest full assessment supplies recommendations after restart");
        var other = new UserService(reopened).createUser("다른친구", 3);
        check(new StarterAssessmentStore(reopened).latest(other.getUserId()).isEmpty(),
                "a new user never inherits another user's recommendation data");
        var otherAreas = LearningArea.catalog().stream().map(area -> new StarterAssessmentRecord.Area(
                area.id(), area.title(), 1, 2, 1000, 1, area.id().equals("logic") ? 10 : 80,
                AssessmentScoreMethod.LEGACY_PERCENT)).toList();
        reopened.saveStarterAssessment(new StarterAssessmentRecord("other-test", other.getUserId(), Instant.now(), otherAreas));
        check(new StarterAssessmentStore(new TextFileRepository(directory)).latest(other.getUserId()).orElseThrow()
                .recommendedAreas().getFirst().areaId().equals("logic")
                && new StarterAssessmentStore(reopened).latest(userId).orElseThrow().equals(restored),
                "recommendations remain isolated by user and score method");
        var convertedBest = new ClassroomService(reopened).bestRecords(userId);
        check(convertedBest.get("test:math").score() == 3963,
                "best final score combines full tests and single-area games");
        check(convertedBest.get("test:spatial").score() == 608
                && convertedBest.get("test:flexibility").score() == 407
                && convertedBest.get("test-legacy:math").score() == 100, "best records apply current ratios but preserve legacy points");
        var sparseAreas = LearningArea.catalog().stream().map(area -> new StarterAssessmentRecord.Area(
                area.id(), area.title(), 0, 0, 0, 1, 0)).toList();
        sparseAreas = new java.util.ArrayList<>(sparseAreas);
        sparseAreas.set(0, new StarterAssessmentRecord.Area("math", "수학", 2, 2, 1000, 1, 500));
        var withSkippedAreas = new StarterAssessmentRecord("with-skips", userId, Instant.now(), sparseAreas);
        reopened.saveStarterAssessment(withSkippedAreas);
        var afterSkippedAreas = new ClassroomService(new TextFileRepository(directory)).bestRecords(userId);
        check(afterSkippedAreas.equals(convertedBest),
                "unanswered assessment areas preserve prior valid best scores");
        check(reopened.loadStarterAssessments(userId).stream()
                .filter(record -> record.id().equals("with-skips"))
                .findFirst().orElseThrow().areas().get(1).attemptedCount() == 0,
                "completed assessment snapshot preserves skipped-area zero attempts without inventing answers");
        String sparseUserId = new UserService(reopened).createUser("미응답검증", 3).getUserId();
        reopened.saveStarterAssessment(new StarterAssessmentRecord("sparse-only", sparseUserId, Instant.now(), sparseAreas));
        var sparseDisk = new TextFileRepository(directory);
        var sparseBest = new ClassroomService(sparseDisk).bestRecords(sparseUserId);
        check(sparseBest.keySet().equals(java.util.Set.of("test:math"))
                && sparseBest.get("test:math").score() == sparseAreas.getFirst().finalScore(),
                "new user has only answered areas in best scores after restart");
        check(sparseDisk.loadStarterAssessments(sparseUserId).getFirst().areas().stream()
                .filter(area -> !area.areaId().equals("math")).allMatch(area -> area.attemptedCount() == 0),
                "all five unanswered areas remain in stored assessment snapshot");
        reopened.saveAreaGameRecord(new AreaGameRecord("unanswered-game", sparseUserId, Instant.now(), sparseAreas.get(2)));
        check(new ClassroomService(new TextFileRepository(directory)).bestRecords(sparseUserId).equals(sparseBest),
                "unanswered single-area game also stays out of best scores");
        reopened.saveAreaGameRecord(new AreaGameRecord("wrong-game", sparseUserId, Instant.now(),
                new StarterAssessmentRecord.Area("logic", "논리추론능력", 0, 1, 1000, 1, 0)));
        var withWrongAnswer = new ClassroomService(new TextFileRepository(directory)).bestRecords(sparseUserId);
        check(withWrongAnswer.keySet().equals(java.util.Set.of("test:math", "test:logic"))
                && withWrongAnswer.get("test:logic").score() == 0,
                "submitted wrong answer remains a real zero score rather than unanswered");
        Instant practiceTime = Instant.now();
        var practice = new KnowledgeResult("practice-session", userId, ActivityType.LEARNING,
                SessionStatus.COMPLETED, practiceTime, practiceTime, false, 1, 0, 0,
                ScoreStatus.NOT_CALCULATED, List.of(new KnowledgeAreaAssignment("수학", 1)));
        reopened.saveKnowledgeResult(practice, List.of());
        check(new PracticeService(reopened).getSavedTests(userId).isEmpty()
                && new ClassroomService(reopened).bestRecords(userId).equals(afterSkippedAreas),
                "practice records stay out of test history and cognitive recommendation scores");
        var store = new StarterAssessmentStore(reopened);
        var resaved = store.prepare(userId, restored);
        store.save(resaved);
        var twiceRestored = new StarterAssessmentStore(new TextFileRepository(directory)).latest(userId).orElseThrow();
        check(twiceRestored.equals(restored) && resaved.areas().getFirst().score() == 7320,
                "saving and reopening results never applies the conversion twice");
        check(twiceRestored.recommendedAreas().equals(restored.recommendedAreas()),
                "saving and reopening preserves recommendations without extra recommendation files");
        Path file = directory.resolve("area-game-results.txt");
        String valid = Files.readString(file);
        Files.writeString(file, valid.replace("DIFFICULTY_TIME", "UNKNOWN_SCORE"));
        try { reopened.loadAreaGameRecords(userId); throw new AssertionError("unknown score method accepted"); }
        catch (java.io.IOException expected) { }
        finally { Files.writeString(file, valid); }
        System.out.println("Score storage OK: legacy schema, method separation, scores above 100, restart and idempotent saves");
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
