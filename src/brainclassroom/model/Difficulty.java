package brainclassroom.model;

/** 인지 게임의 1~5단계 난이도. 지식퀴즈 난이도는 별도로 정의한다. */
public enum Difficulty {
    LEVEL_1("LEVEL_1"),
    LEVEL_2("LEVEL_2"),
    LEVEL_3("LEVEL_3"),
    LEVEL_4("LEVEL_4"),
    LEVEL_5("LEVEL_5");

    private final String storageCode;

    Difficulty(String storageCode) { this.storageCode = storageCode; }

    /** Stable textual value for persistence; never use ordinal(). */
    public String getStorageCode() { return storageCode; }

    public static Difficulty fromStorageCode(String code) {
        for (Difficulty value : values()) {
            if (value.storageCode.equals(code)) return value;
        }
        throw new IllegalArgumentException("알 수 없는 난이도 코드: " + code);
    }
}
