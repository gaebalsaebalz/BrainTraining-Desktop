package brainclassroom.model;

/**
 * 회전 도형 판별 게임에서 입력 하나를 판정한 결과. 오답은 예외가 아니라 이 결과로 전달한다.
 * 추가 시간과 난이도 변경은 공통 진행 서비스가 이 결과를 받아서 처리한다.
 */
public final class RotationJudgement {
    private final boolean correct;
    private final int correctOptionNumber;
    private final boolean mirrorError;

    /**
     * @param correct 정답 여부
     * @param correctOptionNumber 정답 보기 번호 (1부터)
     * @param mirrorError 좌우가 반전된 도형을 골라서 틀렸는지 여부(오류 유형). 정답이면 false여야 한다.
     * @throws IllegalArgumentException 번호가 1 미만이거나, 정답인데 mirrorError가 true인 경우
     */
    public RotationJudgement(boolean correct, int correctOptionNumber, boolean mirrorError) {
        if (correctOptionNumber < 1) {
            throw new IllegalArgumentException("correctOptionNumber는 1 이상이어야 합니다.");
        }
        if (correct && mirrorError) {
            throw new IllegalArgumentException("정답이면 mirrorError는 false여야 합니다.");
        }
        this.correct = correct;
        this.correctOptionNumber = correctOptionNumber;
        this.mirrorError = mirrorError;
    }

    public boolean isCorrect() {
        return correct;
    }

    public int getCorrectOptionNumber() {
        return correctOptionNumber;
    }

    public boolean isMirrorError() {
        return mirrorError;
    }
}
