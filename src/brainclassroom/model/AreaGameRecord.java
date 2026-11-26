package brainclassroom.model;

import java.time.Instant;
import java.util.Objects;

/** 메인에서 다시 플레이한 시작 테스트 한 분야의 완료 기록. */
public record AreaGameRecord(String id, String userId, Instant completedAt, StarterAssessmentRecord.Area result) {
    public AreaGameRecord {
        if (id == null || id.isBlank() || userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("게임 완료 ID와 학원생 ID가 필요합니다.");
        }
        Objects.requireNonNull(completedAt);
        Objects.requireNonNull(result);
    }
}
