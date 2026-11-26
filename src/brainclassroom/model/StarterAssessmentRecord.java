package brainclassroom.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/** 시작용 6분야 테스트의 완료 기록. 정식 인지 측정 기록과 분리해 보관한다. */
public record StarterAssessmentRecord(String id, String userId, Instant completedAt, List<Area> areas) {
    public static final List<String> AREA_IDS = List.of("math", "logic", "spatial", "memory", "attention", "flexibility");

    public StarterAssessmentRecord {
        if (id == null || id.isBlank() || userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("테스트와 사용자 ID가 필요합니다.");
        }
        Objects.requireNonNull(completedAt, "완료 시각");
        areas = List.copyOf(areas);
        if (areas.stream().map(Area::scoreMethod).distinct().count() != 1) {
            throw new IllegalArgumentException("한 테스트에는 같은 점수 방식이 필요합니다.");
        }
        if (!areas.stream().map(Area::areaId).toList().equals(AREA_IDS)) {
            throw new IllegalArgumentException("완료한 6개 분야 결과가 순서대로 필요합니다.");
        }
    }

    public record Area(String areaId, String title, int correctCount, int attemptedCount,
            long totalCorrectResponseMillis, int reachedDifficulty, int score, AssessmentScoreMethod scoreMethod) {
        /** score에는 원점수를 보관하며 저장·재실행으로 환산이 중복되지 않는다. */
        public int finalScore() { return scoreMethod.finalScore(areaId, score); }

        public Area(String areaId, String title, int correctCount, int attemptedCount,
                long totalCorrectResponseMillis, int reachedDifficulty, int score) {
            this(areaId, title, correctCount, attemptedCount, totalCorrectResponseMillis, reachedDifficulty, score,
                    AssessmentScoreMethod.DIFFICULTY_TIME);
        }

        public Area {
            if (!AREA_IDS.contains(areaId) || title == null || title.isBlank()
                    || correctCount < 0 || attemptedCount < correctCount || totalCorrectResponseMillis < 0
                    || reachedDifficulty < 1 || reachedDifficulty > 3 || scoreMethod == null || !scoreMethod.accepts(score)) {
                throw new IllegalArgumentException("분야별 결과 범위를 확인해 주세요.");
            }
        }
    }
}
