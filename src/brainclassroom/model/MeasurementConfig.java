package brainclassroom.model;

/**
 * 인지 측정 공통 시간·난이도 정책.
 * proposedDefaults()의 값은 기획안의 초기 제안이며 팀 확정 전에는 교체할 수 있다.
 */
public final class MeasurementConfig {
    private static final long NANOS_PER_MILLI = 1_000_000L;
    private final Difficulty initialDifficulty;
    private final long initialMillis;
    private final long bonusMillis;
    private final long remainingCapMillis;
    private final long totalLimitMillis;
    private final int maxProblems;
    private final String policyVersion;

    public MeasurementConfig(Difficulty initialDifficulty, long initialMillis, long bonusMillis,
            long remainingCapMillis, long totalLimitMillis, int maxProblems, String policyVersion) {
        if (initialDifficulty == null || policyVersion == null || policyVersion.trim().isEmpty()) {
            throw new IllegalArgumentException("시작 난이도와 정책 버전이 필요합니다.");
        }
        if (initialMillis <= 0 || bonusMillis < 0 || remainingCapMillis < initialMillis
                || totalLimitMillis <= 0 || maxProblems <= 0) {
            throw new IllegalArgumentException("측정 설정의 시간과 문항 한도를 확인하세요.");
        }
        long max = Long.MAX_VALUE / NANOS_PER_MILLI;
        if (initialMillis > max || bonusMillis > max || remainingCapMillis > max
                || totalLimitMillis > max) {
            throw new IllegalArgumentException("시간 값이 너무 큽니다.");
        }
        this.initialDifficulty = initialDifficulty;
        this.initialMillis = initialMillis;
        this.bonusMillis = bonusMillis;
        this.remainingCapMillis = remainingCapMillis;
        this.totalLimitMillis = totalLimitMillis;
        this.maxProblems = maxProblems;
        this.policyVersion = policyVersion;
    }

    /** 45초 시작, 정답 +5초, 잔여 60초, 전체 120초, 최대 15문항: 검토 중인 제안값. */
    public static MeasurementConfig proposedDefaults() {
        return new MeasurementConfig(Difficulty.LEVEL_1, 45_000L, 5_000L,
                60_000L, 120_000L, 15, "draft-v1");
    }

    public Difficulty getInitialDifficulty() { return initialDifficulty; }
    public long getInitialMillis() { return initialMillis; }
    public long getBonusMillis() { return bonusMillis; }
    public long getRemainingCapMillis() { return remainingCapMillis; }
    public long getTotalLimitMillis() { return totalLimitMillis; }
    public int getMaxProblems() { return maxProblems; }
    public String getPolicyVersion() { return policyVersion; }
}
