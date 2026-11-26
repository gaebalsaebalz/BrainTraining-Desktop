package brainclassroom.service;

import brainclassroom.model.AssessmentScoreMethod;
import brainclassroom.model.StarterAssessmentRecord;
import brainclassroom.model.StarterAssessmentRecord.Area;
import java.util.ArrayList;
import java.util.List;

/** 추천 기준, 미응답, 동점과 이전 점수 방식의 경계를 검증한다. */
public final class PracticeRecommendationCheck {
    private static int checks;

    private PracticeRecommendationCheck() { }

    public static void main(String[] args) {
        var source = legacy(90, 40, 75, 80, 60, 70);
        check(ids(source).equals(List.of("logic")), "가장 낮은 응답 분야만 추천");
        check(source.get(0).score() == 90 && source.get(1).score() == 40, "원본 점수 보존");
        check(ids(legacy(90, 40, 75, 80, 40, 70)).equals(List.of("logic", "attention")),
                "최저점 동점은 분야 순서대로 모두 추천");
        check(ids(legacy(0, 100, 75, 80, 60, 70)).equals(List.of("math")),
                "실제로 답한 0점은 비교에 포함");

        var unanswered = new ArrayList<>(legacy(90, 40, 0, 80, 60, 70));
        unanswered.set(2, area(2, 0, 0, AssessmentScoreMethod.LEGACY_PERCENT));
        check(ids(unanswered).equals(List.of("logic")), "미응답 0점은 추천에서 제외");
        check(ids(legacy(50, 50, 50, 50, 50, 50)).isEmpty(), "모두 동점이면 추천 보류");
        check(ids(legacy(0, 0, 0, 0, 0, 0)).isEmpty(), "모두 제출한 0점도 동점으로 처리");
        var sparse = new ArrayList<Area>();
        for (int i = 0; i < 6; i++) sparse.add(area(i, 0, 0, AssessmentScoreMethod.LEGACY_PERCENT));
        check(ids(sparse).isEmpty(), "전체 미응답이면 추천 없음");
        sparse.set(0, area(0, 0, 1, AssessmentScoreMethod.LEGACY_PERCENT));
        check(ids(sparse).isEmpty(), "한 분야 응답으로 약점 판단 보류");
        sparse.set(1, area(1, 100, 1, AssessmentScoreMethod.LEGACY_PERCENT));
        check(ids(sparse).equals(List.of("math")), "두 응답 분야의 0점과 양수 비교");

        var converted = areas(AssessmentScoreMethod.DIFFICULTY_TIME, 300, 400, 1205, 600, 700, 1800);
        var recommendation = PracticeRecommendationService.recommend(converted);
        check(recommendation.size() == 1 && recommendation.getFirst().areaId().equals("attention")
                && recommendation.getFirst().score() == 700 && recommendation.getFirst().finalScore() == 70,
                "원점수 크기가 아닌 분야별 환산점수로 추천하고 원점수 보존");
        check(ids(areas(AssessmentScoreMethod.DIFFICULTY_TIME, 300, 400, 1205, 300, 1000, 1800)).isEmpty(),
                "서로 다른 원점수라도 환산점수가 같으면 추천 보류");
        var maximum = areas(AssessmentScoreMethod.DIFFICULTY_TIME,
                Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE,
                Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
        check(ids(maximum).equals(List.of("flexibility")), "큰 누적점수도 기존 환산 기준 사용");
        reject(() -> recommendation.clear(), UnsupportedOperationException.class, "반환 목록 수정 차단");
        check(ids(legacy(10, 80, 70, 60, 50, 40)).equals(List.of("math"))
                && ids(source).equals(List.of("logic")), "다른 회차 추천이 이전 입력에 영향 없음");

        var mixed = new ArrayList<>(source);
        mixed.set(1, area(1, 40, 1, AssessmentScoreMethod.DIFFICULTY_TIME));
        reject(() -> ids(mixed), IllegalArgumentException.class, "점수 방식 혼합 거부");
        reject(() -> ids(source.subList(0, 5)), IllegalArgumentException.class, "불완전한 회차 거부");
        var duplicate = new ArrayList<>(source);
        duplicate.set(1, duplicate.getFirst());
        reject(() -> ids(duplicate), IllegalArgumentException.class, "중복 분야 거부");
        reject(() -> ids(List.of()), IllegalArgumentException.class, "빈 회차 거부");
        reject(() -> PracticeRecommendationService.recommend(null), NullPointerException.class, "누락 입력 거부");
        System.out.println("PracticeRecommendationCheck OK: " + checks + " checks");
    }

    private static List<String> ids(List<Area> source) {
        return PracticeRecommendationService.recommend(source).stream().map(Area::areaId).toList();
    }

    private static List<Area> legacy(int... scores) {
        return areas(AssessmentScoreMethod.LEGACY_PERCENT, scores);
    }

    private static List<Area> areas(AssessmentScoreMethod method, int... scores) {
        var result = new ArrayList<Area>();
        for (int i = 0; i < 6; i++) result.add(area(i, scores[i], 1, method));
        return result;
    }

    private static Area area(int index, int score, int attempts, AssessmentScoreMethod method) {
        String id = StarterAssessmentRecord.AREA_IDS.get(index);
        return new Area(id, id, 0, attempts, 0, 1, score, method);
    }

    private static void reject(Runnable action, Class<? extends RuntimeException> type, String message) {
        try {
            action.run();
        } catch (RuntimeException expected) {
            check(type.isInstance(expected), message);
            return;
        }
        throw new AssertionError(message);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
