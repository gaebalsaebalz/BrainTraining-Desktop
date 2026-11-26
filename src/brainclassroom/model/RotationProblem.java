package brainclassroom.model;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * 회전 도형 판별 게임의 문제 하나. 정답을 포함하므로 백엔드 안에서만 사용한다.
 * 화면에는 toView()로 만든 RotationProblemView를 전달한다.
 */
public final class RotationProblem {
    private final RotationProblemView view;
    private final int correctOptionNumber;
    private final Set<Integer> mirroredOptionNumbers;

    /**
     * @param problemId 비어 있지 않은 문제 ID
     * @param difficulty 이 문제의 난이도
     * @param baseShape 기준 도형
     * @param options 선택지 도형 2개 이상
     * @param correctOptionNumber 정답 보기 번호 (1부터, 선택지 개수 이하)
     * @param mirroredOptionNumbers 기준 도형을 좌우 반전한 오답의 보기 번호. 없으면 빈 집합.
     *                              정답 번호를 포함할 수 없다.
     * @throws IllegalArgumentException 필수 값이 없거나 번호가 범위를 벗어난 경우
     */
    public RotationProblem(String problemId, Difficulty difficulty, ShapeGrid baseShape,
            List<ShapeGrid> options, int correctOptionNumber, Set<Integer> mirroredOptionNumbers) {
        this.view = new RotationProblemView(problemId, difficulty, baseShape, options);
        int optionCount = view.getOptions().size();
        if (correctOptionNumber < 1 || correctOptionNumber > optionCount) {
            throw new IllegalArgumentException("correctOptionNumber는 1 이상 선택지 개수 이하여야 합니다.");
        }
        if (mirroredOptionNumbers == null) {
            throw new IllegalArgumentException("mirroredOptionNumbers는 null일 수 없습니다.");
        }
        // Set.of(...)처럼 contains(null)을 허용하지 않는 집합도 받을 수 있도록 요소를 직접 확인한다.
        for (Integer number : mirroredOptionNumbers) {
            if (number == null) {
                throw new IllegalArgumentException("mirroredOptionNumbers는 null을 포함할 수 없습니다.");
            }
            if (number < 1 || number > optionCount || number == correctOptionNumber) {
                throw new IllegalArgumentException("반전 도형 번호는 정답이 아닌 선택지 번호여야 합니다.");
            }
        }
        this.correctOptionNumber = correctOptionNumber;
        this.mirroredOptionNumbers = Collections.unmodifiableSet(new TreeSet<>(mirroredOptionNumbers));
    }

    /** 정답이 빠진 화면용 문제를 반환한다. */
    public RotationProblemView toView() {
        return view;
    }

    public String getProblemId() {
        return view.getProblemId();
    }

    public Difficulty getDifficulty() {
        return view.getDifficulty();
    }

    public int getOptionCount() {
        return view.getOptions().size();
    }

    public int getCorrectOptionNumber() {
        return correctOptionNumber;
    }

    /** 수정할 수 없는 집합을 반환한다. */
    public Set<Integer> getMirroredOptionNumbers() {
        return mirroredOptionNumbers;
    }
}
