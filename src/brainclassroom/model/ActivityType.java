package brainclassroom.model;

/**
 * 지식 문제 회차의 활동 초안. 인지 게임 모드는 GameMode를 사용한다.
 * TEST 지원 여부와 REVIEW 범위는 지식학습 요구 검토 후 확정한다.
 */
public enum ActivityType {
    TEST("TEST"),
    LEARNING("LEARNING"),
    REVIEW("REVIEW");

    private final String storageCode;

    ActivityType(String storageCode) { this.storageCode = storageCode; }

    /** Stable textual value for persistence; never use ordinal(). */
    public String getStorageCode() { return storageCode; }

    public static ActivityType fromStorageCode(String code) {
        for (ActivityType value : values()) {
            if (value.storageCode.equals(code)) return value;
        }
        throw new IllegalArgumentException("알 수 없는 지식 활동 코드: " + code);
    }
}
