package brainclassroom.onboarding;

import brainclassroom.model.SessionStatus.Storage.FileRepository;
import brainclassroom.model.StarterAssessmentRecord;
import java.io.IOException;
import java.time.Instant;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** 시작 테스트의 화면 결과와 영구 기록을 연결한다. 점수를 다시 계산하지 않는다. */
public final class StarterAssessmentStore {
    private final FileRepository repository;

    public StarterAssessmentStore(FileRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    /** 저장 재시도에는 같은 완료 기록을 사용한다. */
    public StarterAssessmentRecord prepare(String userId, AssessmentResult result) {
        return new StarterAssessmentRecord(UUID.randomUUID().toString(), userId, Instant.now(),
                result.areas().stream().map(area -> new StarterAssessmentRecord.Area(area.areaId(), area.title(),
                        area.correctCount(), area.attemptedCount(), area.totalCorrectResponseMillis(),
                        area.reachedDifficulty(), area.score(), area.scoreMethod())).toList());
    }

    public void save(StarterAssessmentRecord record) throws IOException {
        repository.saveStarterAssessment(record);
    }

    public Optional<AssessmentResult> latest(String userId) throws IOException {
        return repository.loadStarterAssessments(userId).stream()
                .max(Comparator.comparing(StarterAssessmentRecord::completedAt))
                .map(record -> new AssessmentResult(record.areas().stream().map(area ->
                        new AssessmentResult.AreaResult(area.areaId(), area.title(), area.correctCount(),
                                area.attemptedCount(), area.totalCorrectResponseMillis(),
                                area.reachedDifficulty(), area.score(), area.scoreMethod())).toList()));
    }
}
