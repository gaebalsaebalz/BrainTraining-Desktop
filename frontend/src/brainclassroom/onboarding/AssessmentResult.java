package brainclassroom.onboarding;

import brainclassroom.model.AssessmentScoreMethod;
import brainclassroom.model.StarterAssessmentRecord;
import brainclassroom.service.PracticeRecommendationService;
import java.util.List;

/** 분야별 원점수와 환산된 최종점수. 같은 회차의 최종 최고점에 대한 비율로 비교한다. */
public record AssessmentResult(List<AreaResult> areas) {
    private static final List<String> AREA_IDS = List.of(
            "math", "logic", "spatial", "memory", "attention", "flexibility");

    public AssessmentResult {
        areas = List.copyOf(areas);
        if (!areas.stream().map(AreaResult::areaId).toList().equals(AREA_IDS)
                || areas.stream().map(AreaResult::scoreMethod).distinct().count() != 1) {
            throw new IllegalArgumentException("같은 점수 방식의 6개 분야 결과가 순서대로 필요합니다.");
        }
    }

    public record AreaResult(String areaId, String title, int correctCount, int attemptedCount,
            long totalCorrectResponseMillis, int reachedDifficulty, int score, AssessmentScoreMethod scoreMethod) {
        public AreaResult(String areaId, String title, int correctCount, int attemptedCount,
                long totalCorrectResponseMillis, int reachedDifficulty, int score) {
            this(areaId, title, correctCount, attemptedCount, totalCorrectResponseMillis, reachedDifficulty, score,
                    AssessmentScoreMethod.DIFFICULTY_TIME);
        }

        public AreaResult {
            if (!AREA_IDS.contains(areaId) || title == null || title.isBlank()
                    || correctCount < 0 || attemptedCount < correctCount || totalCorrectResponseMillis < 0
                    || reachedDifficulty < 1 || reachedDifficulty > 3 || scoreMethod == null || !scoreMethod.accepts(score)) {
                throw new IllegalArgumentException("분야별 결과 범위를 확인해 주세요.");
            }
        }

        public int questionCount() { return attemptedCount; }
        public int finalScore() { return scoreMethod.finalScore(areaId, score); }
        public long averageCorrectResponseMillis() { return correctCount == 0 ? 0 : totalCorrectResponseMillis / correctCount; }
        public boolean hasResponses() { return attemptedCount > 0; }
    }

    public int maximumScore() {
        return areas.stream().filter(AreaResult::hasResponses).mapToInt(AreaResult::finalScore).max().orElse(0);
    }

    public double relativeScore(AreaResult area) {
        int maximum = maximumScore();
        return !area.hasResponses() || maximum == 0 ? 0 : area.finalScore() / (double) maximum;
    }

    public boolean usesLegacyScores() { return areas.getFirst().scoreMethod() == AssessmentScoreMethod.LEGACY_PERCENT; }

    private boolean strongest(AreaResult area) { return area.hasResponses() && area.finalScore() > 0 && area.finalScore() == maximumScore(); }
    private String strongestNames() {
        return areas.stream().filter(this::strongest).map(AreaResult::title).collect(java.util.stream.Collectors.joining(", "));
    }
    /** 화면과 재조회한 결과에 같은 백엔드 추천 기준을 적용한다. */
    public List<StarterAssessmentRecord.Area> recommendedAreas() {
        List<StarterAssessmentRecord.Area> scores = areas.stream().map(area -> new StarterAssessmentRecord.Area(
                area.areaId(), area.title(), area.correctCount(), area.attemptedCount(),
                area.totalCorrectResponseMillis(), area.reachedDifficulty(), area.score(), area.scoreMethod())).toList();
        return PracticeRecommendationService.recommend(scores);
    }

    private String practiceNames() {
        return recommendedAreas().stream().map(StarterAssessmentRecord.Area::title)
                .collect(java.util.stream.Collectors.joining(", "));
    }

    public String strengthTitles() {
        String names = strongestNames();
        return names.isEmpty() ? "연습하며 함께 찾아봐요" : names;
    }
    public String practiceTitles() {
        String names = practiceNames();
        if (areas.stream().filter(AreaResult::hasResponses).count() < 2) return "두 분야 이상에 답해 보세요";
        return names.isEmpty() ? "좋아하는 분야부터 도전해요" : names;
    }
    public String strengthText() {
        if (areas.stream().noneMatch(AreaResult::hasResponses)) return "아직 응답 기록이 없어요. 준비가 되면 다시 도전해 봐요.";
        String names = strongestNames();
        return names.isEmpty() ? "끝까지 도전했어요. 연습하며 잘하는 분야를 찾아봐요."
                : names + " 분야에서 이번 테스트의 가장 높은 점수를 쌓았어요.";
    }
    public String practiceText() {
        if (areas.stream().filter(AreaResult::hasResponses).count() < 2) {
            return "두 분야 이상에 답하면 이번 점수를 비교해 연습할 분야를 추천해 드려요.";
        }
        String names = practiceNames();
        return names.isEmpty() ? "응답한 분야의 점수가 같아요. 좋아하는 분야부터 도전해 봐요."
                : names + " 분야의 이번 점수가 상대적으로 낮았어요. 함께 연습해 봐요.";
    }
}
