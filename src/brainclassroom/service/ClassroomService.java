package brainclassroom.service;

import brainclassroom.model.LocalTrainingRecord;
import brainclassroom.model.MascotStyle;
import brainclassroom.model.StudentCard;
import brainclassroom.model.SessionStatus;
import brainclassroom.model.SessionStatus.Storage.FileRepository;
import java.io.IOException;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** 꾸미기 저장과 학원생별 실제 게임 최고 기록. 점수 계산은 각 게임이 담당한다. */
public final class ClassroomService {
    public record BestRecord(Double score, int correctCount) {
        private BestRecord merge(Double otherScore, int otherCorrect) {
            Double highest = score == null ? otherScore : otherScore == null ? score : Math.max(score, otherScore);
            return new BestRecord(highest, Math.max(correctCount, otherCorrect));
        }
    }
    private final FileRepository repository;
    private final UserService users;

    public ClassroomService(FileRepository repository) {
        this.repository = Objects.requireNonNull(repository);
        users = new UserService(repository);
    }

    public String saveMascot(String userId, String avatar) throws IOException {
        MascotStyle.fromAvatar(avatar);
        UserService.StudentSlot slot = users.getStudentSlots().stream()
                .filter(value -> value.user().getUserId().equals(userId)).findFirst()
                .orElseThrow(() -> new IOException("학원생을 찾을 수 없습니다."));
        StudentCard old = slot.card();
        users.saveStudent(new StudentCard(slot.user(), slot.index(), old == null ? Math.min(13, slot.user().getGrade() + 6) : old.age(),
                old == null ? "선택 안 함" : old.gender(), avatar, old == null ? null : old.birthDate()));
        return avatar;
    }

    public LocalTrainingRecord prepareTraining(String userId, String areaId, Integer score, int correct, String reason) {
        return new LocalTrainingRecord(UUID.randomUUID().toString(), userId, areaId, Instant.now(), score, correct, reason);
    }

    public void saveTraining(LocalTrainingRecord result) throws IOException { repository.saveLocalTrainingRecord(result); }

    public brainclassroom.model.AreaGameRecord prepareAreaGame(String userId, brainclassroom.model.StarterAssessmentRecord.Area result) {
        return new brainclassroom.model.AreaGameRecord(UUID.randomUUID().toString(), userId, Instant.now(), result);
    }

    public void saveAreaGame(brainclassroom.model.AreaGameRecord record) throws IOException { repository.saveAreaGameRecord(record); }

    public Map<String, BestRecord> bestRecords(String userId) throws IOException {
        var records = new HashMap<String, BestRecord>();
        for (LocalTrainingRecord result : repository.loadLocalTrainingRecords(userId)) {
            Double score = result.score() == null ? null : result.score().doubleValue();
            records.merge("training:" + result.areaId(), new BestRecord(score, result.correctCount()),
                    (a, b) -> a.merge(b.score(), b.correctCount()));
        }
        for (var result : repository.loadMeasurementResults(userId)) {
            if (result.getStatus() == SessionStatus.COMPLETED && result.getGameId().equals("rotating-shape")) {
                records.merge("measurement:spatial", new BestRecord(result.getScoreValue(), result.getCorrectCount()),
                        (a, b) -> a.merge(b.score(), b.correctCount()));
            }
        }
        for (var result : repository.loadStarterAssessments(userId)) {
            for (var area : result.areas()) mergeTestRecord(records, area);
        }
        for (var result : repository.loadAreaGameRecords(userId)) mergeTestRecord(records, result.result());
        return Map.copyOf(records);
    }
    private static void mergeTestRecord(Map<String, BestRecord> records, brainclassroom.model.StarterAssessmentRecord.Area area) {
        // A skipped or unanswered area remains part of the assessment snapshot,
        // but it must not appear as a real zero-score best record.
        if (area.attemptedCount() == 0) {
            return;
        }
        String prefix = area.scoreMethod() == brainclassroom.model.AssessmentScoreMethod.DIFFICULTY_TIME ? "test:" : "test-legacy:";
        records.merge(prefix + area.areaId(), new BestRecord((double) area.finalScore(), area.correctCount()),
                (a, b) -> a.merge(b.score(), b.correctCount()));
    }
}
