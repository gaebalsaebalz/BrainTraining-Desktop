package brainclassroom.service;

import brainclassroom.model.StarterAssessmentRecord;
import brainclassroom.model.StarterAssessmentRecord.Area;
import java.util.List;

/** 한 회차의 응답한 분야 중 환산점수가 가장 낮은 분야를 연습 대상으로 제안한다. */
public final class PracticeRecommendationService {
    private PracticeRecommendationService() { }

    /** 같은 점수 방식의 6분야 결과를 받아 최저점 동점 분야를 원래 순서대로 반환한다. */
    public static List<Area> recommend(List<Area> areas) {
        List<Area> snapshot = List.copyOf(areas);
        if (!snapshot.stream().map(Area::areaId).toList().equals(StarterAssessmentRecord.AREA_IDS)
                || snapshot.stream().map(Area::scoreMethod).distinct().count() != 1) {
            throw new IllegalArgumentException("같은 점수 방식의 6개 분야 결과가 순서대로 필요합니다.");
        }
        List<Area> answered = snapshot.stream().filter(area -> area.attemptedCount() > 0).toList();
        int minimum = answered.stream().mapToInt(Area::finalScore).min().orElse(0);
        if (answered.stream().noneMatch(area -> area.finalScore() > minimum)) {
            return List.of();
        }
        return answered.stream().filter(area -> area.finalScore() == minimum).toList();
    }
}
