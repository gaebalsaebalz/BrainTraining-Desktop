package brainclassroom.model;

import java.util.Optional;

/**
 * 인지 게임의 종류. 각 게임은 고정 게임 ID, 하나의 인지 영역, 하나의 모드를 가진다.
 * 저장과 화면 연결에는 ordinal이 아니라 getGameId()의 고정 문자열을 사용한다.
 */
public enum GameType {
    ROTATING_SHAPE("rotating-shape", CognitiveArea.SPATIAL_PERCEPTION, GameMode.MEASUREMENT),  // 회전 도형 판별
    TRACK_BUILDING("track-building", CognitiveArea.SPATIAL_PERCEPTION, GameMode.TRAINING);     // 기차 선로 건설

    private final String gameId;
    private final CognitiveArea area;
    private final GameMode mode;

    GameType(String gameId, CognitiveArea area, GameMode mode) {
        this.gameId = gameId;
        this.area = area;
        this.mode = mode;
    }

    /** 데이터와 화면에서 게임을 가리키는 고정 ID. */
    public String getGameId() {
        return gameId;
    }

    public CognitiveArea getArea() {
        return area;
    }

    public GameMode getMode() {
        return mode;
    }

    /** 게임 ID로 종류를 찾는다. 없는 ID이거나 null이면 빈 Optional을 반환한다. */
    public static Optional<GameType> fromGameId(String gameId) {
        for (GameType type : values()) {
            if (type.gameId.equals(gameId)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
