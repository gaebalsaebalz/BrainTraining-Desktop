package brainclassroom.model;

import java.time.Instant;
import java.util.Objects;

/** 로컬 학습 게임의 실제 완료 점수. 점수를 산출하지 않는 게임은 score가 null이다. */
public record LocalTrainingRecord(String id, String userId, String areaId, Instant completedAt,
        Integer score, int correctCount, String endReason) {
    public LocalTrainingRecord {
        if (id == null || id.isBlank() || userId == null || userId.isBlank()
                || !StarterAssessmentRecord.AREA_IDS.contains(areaId)
                || (score != null && score < 0) || correctCount < 0 || endReason == null || endReason.isBlank()) {
            throw new IllegalArgumentException("게임 완료 기록을 확인해 주세요.");
        }
        Objects.requireNonNull(completedAt);
    }
}
