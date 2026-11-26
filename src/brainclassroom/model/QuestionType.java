package brainclassroom.model;

/** 지식퀴즈 문제 유형. 인지 게임의 조작 입력은 게임별 계약에서 정의한다. */
public enum QuestionType {
    CHOICE("CHOICE"),
    SHORT_ANSWER("SHORT_ANSWER"),
    SEQUENCE("SEQUENCE");

    private final String storageCode;

    QuestionType(String storageCode) { this.storageCode = storageCode; }

    /** Stable textual value for persistence; never use ordinal(). */
    public String getStorageCode() { return storageCode; }

    public static QuestionType fromStorageCode(String code) {
        for (QuestionType value : values()) {
            if (value.storageCode.equals(code)) return value;
        }
        throw new IllegalArgumentException("알 수 없는 문제 유형 코드: " + code);
    }
}
