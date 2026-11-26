package brainclassroom.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 기차 선로 건설 게임에서 사용자가 제출한 선로 배치 전체.
 * 어느 스테이지에 대한 제출인지 stageId로 밝힌다. 같은 스테이지는 실패한 뒤 다시 제출할 수 있다.
 * 스테이지 조건(격자 범위, 장애물, 조각 개수)에 맞는지는 판정할 때 검사한다.
 * 걸린 시간은 공통 진행 서비스가 측정하므로 이 입력에 포함하지 않는다.
 */
public final class TrackAnswer {
    private final String stageId;
    private final List<TrackPlacement> placements;

    /**
     * @param stageId 화면에 표시된 TrackStage의 스테이지 ID
     * @param placements 놓은 조각 목록. 한 칸에는 조각을 하나만 놓을 수 있다.
     * @throws IllegalArgumentException stageId가 비었거나, 목록이 없거나 null을 포함하거나, 같은 칸에 조각이 겹치는 경우
     */
    public TrackAnswer(String stageId, List<TrackPlacement> placements) {
        if (stageId == null || stageId.trim().isEmpty()) {
            throw new IllegalArgumentException("stageId는 비어 있을 수 없습니다.");
        }
        if (placements == null) {
            throw new IllegalArgumentException("placements는 null일 수 없습니다.");
        }
        // List.of(...)처럼 contains(null)을 허용하지 않는 목록도 받을 수 있도록 요소를 직접 확인한다.
        Set<GridPosition> used = new HashSet<>();
        for (TrackPlacement placement : placements) {
            if (placement == null) {
                throw new IllegalArgumentException("placements는 null을 포함할 수 없습니다.");
            }
            if (!used.add(placement.getPosition())) {
                throw new IllegalArgumentException("한 칸에는 조각을 하나만 놓을 수 있습니다.");
            }
        }
        this.stageId = stageId;
        this.placements = Collections.unmodifiableList(new ArrayList<>(placements));
    }

    public String getStageId() {
        return stageId;
    }

    /** 수정할 수 없는 목록을 반환한다. */
    public List<TrackPlacement> getPlacements() {
        return placements;
    }
}
