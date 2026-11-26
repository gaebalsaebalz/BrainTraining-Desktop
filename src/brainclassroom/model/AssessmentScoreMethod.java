package brainclassroom.model;

/** 이전 100점 기록과 난이도·시간 누적 점수는 서로 다른 척도다. */
public enum AssessmentScoreMethod {
    LEGACY_PERCENT,
    DIFFICULTY_TIME;

    public boolean accepts(int score) {
        return score >= 0 && (this != LEGACY_PERCENT || score <= 100);
    }

    /** 저장된 원점수의 분야별 최종점수. 문항별로 나누지 않고 합계에 한 번 적용한다. */
    public int finalScore(String areaId, int rawScore) {
        if (!accepts(rawScore)) throw new IllegalArgumentException("점수 범위를 확인해 주세요.");
        double adjusted = switch (areaId) {
            case "math", "memory" -> rawScore / 3.0;
            case "logic" -> rawScore / 4.0;
            case "spatial" -> rawScore * 83.0 / 1000.0;
            case "attention" -> rawScore / 10.0;
            case "flexibility" -> rawScore / 18.0;
            default -> throw new IllegalArgumentException("알 수 없는 분야입니다.");
        };
        return this == LEGACY_PERCENT ? rawScore : (int) Math.round(adjusted);
    }
}
