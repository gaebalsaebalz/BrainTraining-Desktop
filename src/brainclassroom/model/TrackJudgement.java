package brainclassroom.model;

import java.util.Optional;

/** 기차 선로 건설 게임에서 제출한 배치를 판정한 결과. 실패해도 같은 스테이지에 다시 도전할 수 있다. */
public final class TrackJudgement {
    private final boolean connected;
    private final GridPosition brokenAt;

    /**
     * @param connected 출발역에서 도착역까지 선로가 이어졌는지 여부
     * @param brokenAt 선로가 끊긴 칸(피드백용). 이어졌으면 null이어야 하고, 실패했어도 위치를 알 수 없으면 null이다.
     * @throws IllegalArgumentException 이어졌는데 brokenAt이 있는 경우
     */
    public TrackJudgement(boolean connected, GridPosition brokenAt) {
        if (connected && brokenAt != null) {
            throw new IllegalArgumentException("선로가 이어졌으면 brokenAt은 null이어야 합니다.");
        }
        this.connected = connected;
        this.brokenAt = brokenAt;
    }

    public boolean isConnected() {
        return connected;
    }

    /** 선로가 끊긴 칸. 없으면 빈 Optional을 반환한다. */
    public Optional<GridPosition> getBrokenAt() {
        return Optional.ofNullable(brokenAt);
    }
}
