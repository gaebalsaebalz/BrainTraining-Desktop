package brainclassroom.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** UI와 분리된 숫자 블록 문제. */
public final class NumberPuzzle {
    public enum Difficulty {
        EASY("쉬움 · 숫자 2종", 2, 3, 4),
        NORMAL("보통 · 숫자 3종", 3, 5, 7),
        HARD("어려움 · 숫자 4종", 4, 7, 9);
        final String label;
        final int kinds;
        final int minCount;
        final int maxCount;
        Difficulty(String label, int kinds, int minCount, int maxCount) {
            this.label = label; this.kinds = kinds;
            this.minCount = minCount; this.maxCount = maxCount;
        }
        @Override public String toString() { return label; }
    }

    private final List<Integer> numbers;
    private final boolean[] removed;
    private final List<Integer> history = new ArrayList<>();
    private final int target;

    public NumberPuzzle(Difficulty difficulty, Random random) {
        List<Integer> pool = new ArrayList<>();
        for (int i = 1; i <= 9; i++) pool.add(i);
        Collections.shuffle(pool, random);
        numbers = new ArrayList<>();
        int count = difficulty.minCount + random.nextInt(difficulty.maxCount - difficulty.minCount + 1);
        // 모든 종류가 적어도 한 번은 등장한다.
        for (int i = 0; i < count; i++) {
            numbers.add(pool.get(i < difficulty.kinds ? i : random.nextInt(difficulty.kinds)));
        }
        Collections.shuffle(numbers, random);
        removed = new boolean[numbers.size()];
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < numbers.size(); i++) indices.add(i);
        Collections.shuffle(indices, random);
        // 실제 부분집합에서 목표를 정해 풀이 가능성을 보장한다.
        int minimumKeep = 2;
        int maximumKeep = Math.max(minimumKeep, numbers.size() - 2);
        int keep = minimumKeep + random.nextInt(maximumKeep - minimumKeep + 1);
        int sum = 0;
        for (int i = 0; i < keep; i++) sum += numbers.get(indices.get(i));
        target = sum;
    }

    public int size() { return numbers.size(); }
    public int number(int index) { return numbers.get(index); }
    public int target() { return target; }
    public boolean removed(int index) { return removed[index]; }
    public int sum() {
        int sum = 0;
        for (int i = 0; i < size(); i++) if (!removed[i]) sum += number(i);
        return sum;
    }
    public boolean solved() { return sum() == target; }
    /** 독립 시연에서 남은 블록으로 목표 합을 만들 수 있는 다음 제거 위치. */
    public int solutionRemoval() {
        for (int keep = 1; keep < (1 << size()); keep++) {
            int sum = 0;
            boolean valid = true;
            for (int index = 0; index < size(); index++) if ((keep & (1 << index)) != 0) {
                if (removed(index)) { valid = false; break; }
                sum += number(index);
            }
            if (valid && sum == target) {
                for (int index = 0; index < size(); index++)
                    if (!removed(index) && (keep & (1 << index)) == 0) return index;
            }
        }
        return -1;
    }
    public void remove(int index) {
        if (!removed[index]) { removed[index] = true; history.add(index); }
    }
    public void undo() {
        if (!history.isEmpty()) removed[history.remove(history.size() - 1)] = false;
    }
    public void reset() {
        java.util.Arrays.fill(removed, false);
        history.clear();
    }
}
