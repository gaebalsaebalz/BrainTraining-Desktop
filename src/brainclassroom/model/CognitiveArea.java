package brainclassroom.model;

/** 인지 측정·훈련 게임의 6개 영역. 지식퀴즈 분야와 구분한다. */
public enum CognitiveArea {
    MATH("MATH"),
    LOGICAL_REASONING("LOGICAL_REASONING"),
    SPATIAL_PERCEPTION("SPATIAL_PERCEPTION"),
    MEMORY("MEMORY"),
    ATTENTION("ATTENTION"),
    COGNITIVE_FLEXIBILITY("COGNITIVE_FLEXIBILITY");

    private final String storageCode;

    CognitiveArea(String storageCode) { this.storageCode = storageCode; }

    /** Stable textual value for persistence; never use ordinal(). */
    public String getStorageCode() { return storageCode; }

    public static CognitiveArea fromStorageCode(String code) {
        for (CognitiveArea value : values()) {
            if (value.storageCode.equals(code)) return value;
        }
        throw new IllegalArgumentException("알 수 없는 인지 영역 코드: " + code);
    }
}
