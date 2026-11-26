package brainclassroom.model;

/** 인지 게임 모드. 지식학습 활동은 ActivityType으로 구분한다. */
public enum GameMode {
    MEASUREMENT("MEASUREMENT"),
    TRAINING("TRAINING");

    private final String storageCode;

    GameMode(String storageCode) { this.storageCode = storageCode; }

    /** Stable textual value for persistence; never use ordinal(). */
    public String getStorageCode() { return storageCode; }

    public static GameMode fromStorageCode(String code) {
        for (GameMode value : values()) {
            if (value.storageCode.equals(code)) return value;
        }
        throw new IllegalArgumentException("알 수 없는 게임 모드 코드: " + code);
    }
}
