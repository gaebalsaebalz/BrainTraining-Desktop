package brainclassroom.model;

/**
 * 회전 도형 판별 게임에서 사용자가 제출한 입력.
 * 어느 문제에 대한 제출인지 problemId로 밝힌다.
 * 응답 시간은 공통 진행 서비스가 측정하므로 이 입력에 포함하지 않는다.
 */
public final class RotationAnswer {
    private final String problemId;
    private final int selectedOptionNumber;

    /**
     * @param problemId 화면에 표시된 RotationProblemView의 문제 ID
     * @param selectedOptionNumber 고른 보기 번호 (1부터). 선택지 개수를 넘는지는 판정할 때 검사한다.
     * @throws IllegalArgumentException problemId가 비었거나 번호가 1 미만인 경우
     */
    public RotationAnswer(String problemId, int selectedOptionNumber) {
        if (problemId == null || problemId.trim().isEmpty()) {
            throw new IllegalArgumentException("problemId는 비어 있을 수 없습니다.");
        }
        if (selectedOptionNumber < 1) {
            throw new IllegalArgumentException("selectedOptionNumber는 1 이상이어야 합니다.");
        }
        this.problemId = problemId;
        this.selectedOptionNumber = selectedOptionNumber;
    }

    public String getProblemId() {
        return problemId;
    }

    public int getSelectedOptionNumber() {
        return selectedOptionNumber;
    }
}
