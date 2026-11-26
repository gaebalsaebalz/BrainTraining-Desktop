package brainclassroom.game;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** EDT에서 세션 서비스 연결, 단계 전환과 애니메이션 종료 상태를 검증한다. */
public final class BrainHammerTest {
    private BrainHammerTest() {
    }

    static Object get(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    static void set(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    static void call(Object target, String name) throws Exception {
        Method method = target.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        method.invoke(target);
    }

    static void hit(Object target, String name, int index) throws Exception {
        Method method = target.getClass().getDeclaredMethod(name, int.class);
        method.setAccessible(true);
        method.invoke(target, index);
    }

    static Object callWithResult(Object target, String name) throws Exception {
        Method method = target.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        return method.invoke(target);
    }

    static java.awt.Rectangle blockBounds(Object tower, int index) throws Exception {
        Method method = tower.getClass().getDeclaredMethod("bounds", int.class);
        method.setAccessible(true);
        return (java.awt.Rectangle) method.invoke(tower, index);
    }

    static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    static void settle(BrainHammer game) throws Exception {
        Object tower = get(game, "tower");
        check((boolean) get(tower, "falling"), "새 블록 낙하 시작");
        NumberPuzzle puzzle = (NumberPuzzle) get(game, "puzzle");
        int sum = puzzle.sum();
        hit(game, "hit", 0);
        check(puzzle.sum() == sum, "낙하 중 입력 차단");
        set(tower, "dropStartedMillis", System.currentTimeMillis() - 1_000L);
        call(tower, "animate");
        check(!(boolean) get(tower, "falling"), "낙하 종료");
    }

    static void advance(BrainHammer game) throws Exception {
        Timer next = (Timer) get(game, "next");
        next.stop();
        for (var listener : next.getActionListeners()) {
            listener.actionPerformed(null);
        }
    }

    static void checkTowerSizing(BrainHammer game, int maximumCount) throws Exception {
        NumberPuzzle puzzle = (NumberPuzzle) get(game, "puzzle");
        Object tower = get(game, "tower");
        call(tower, "stopAnimation");
        JPanel panel = (JPanel) tower;
        panel.setSize(700, 600);
        int height = (int) callWithResult(tower, "blockHeight");
        check(puzzle.size() <= maximumCount, "단계별 최대 블록 수");
        check(height > 0 && height <= 200, "블록 높이는 정사각형 상한 이하");
        int stackHeight = puzzle.size() * height + (puzzle.size() - 1) * 4;
        check(stackHeight <= 450 && 450 - stackHeight < puzzle.size(),
                "블록이 최대 적층 높이를 넘지 않고 최대한 채움");
        for (int index = 0; index < puzzle.size(); index++) {
            java.awt.Rectangle bounds = blockBounds(tower, index);
            check(bounds.width == 200, "모든 난이도의 블록 가로폭 고정");
            check(bounds.height == height && bounds.height <= bounds.width,
                    "모든 블록 높이 동일 및 정사각형 상한 유지");
            if (index > 0) {
                java.awt.Rectangle previous = blockBounds(tower, index - 1);
                check(bounds.y - previous.y == height + 4,
                        "초기 블록이 동일한 pitch로 적층");
            }
        }

        int removedIndex = puzzle.size() / 2;
        puzzle.remove(removedIndex);
        int previousIndex = -1;
        for (int index = 0; index < puzzle.size(); index++) {
            if (puzzle.removed(index)) {
                continue;
            }
            java.awt.Rectangle bounds = blockBounds(tower, index);
            check(bounds.width == 200 && bounds.height == height,
                    "제거 후에도 블록 크기 유지");
            if (previousIndex >= 0) {
                java.awt.Rectangle previous = blockBounds(tower, previousIndex);
                check(bounds.y - previous.y == height + 4,
                        "제거 후 남은 블록이 같은 pitch로 압축");
            }
            previousIndex = index;
        }
    }

    static void checkAllTowerSizes(BrainHammer game) throws Exception {
        int[] minimumCounts = {3, 5, 7};
        int[] maximumCounts = {4, 7, 9};
        Random random = new Random(1_904L);
        for (NumberPuzzle.Difficulty difficulty : NumberPuzzle.Difficulty.values()) {
            boolean[] observed = new boolean[maximumCounts[difficulty.ordinal()] + 1];
            int remaining = maximumCounts[difficulty.ordinal()]
                    - minimumCounts[difficulty.ordinal()] + 1;
            for (int trial = 0; trial < 2_000 && remaining > 0; trial++) {
                NumberPuzzle puzzle = new NumberPuzzle(difficulty, random);
                if (observed[puzzle.size()]) {
                    continue;
                }
                observed[puzzle.size()] = true;
                remaining--;
                set(game, "puzzle", puzzle);
                checkTowerSizing(game, maximumCounts[difficulty.ordinal()]);
            }
            check(remaining == 0, "모든 난이도 허용 블록 수의 Tower 배치 검사");
        }
    }

    static void solve(BrainHammer game) throws Exception {
        settle(game);
        NumberPuzzle puzzle = (NumberPuzzle) get(game, "puzzle");
        for (int mask = 1; mask < 1 << puzzle.size(); mask++) {
            int sum = 0;
            for (int i = 0; i < puzzle.size(); i++) {
                if ((mask & (1 << i)) != 0) {
                    sum += puzzle.number(i);
                }
            }
            if (sum != puzzle.target()) {
                continue;
            }
            for (int i = 0; i < puzzle.size(); i++) {
                if ((mask & (1 << i)) == 0) {
                    hit(game, "completeHit", i);
                }
            }
            return;
        }
        throw new AssertionError("풀이 가능한 숫자 조합이 없습니다.");
    }

    static int[] removablePair(NumberPuzzle puzzle) {
        int initial = puzzle.sum();
        for (int first = 0; first < puzzle.size(); first++) {
            for (int second = 0; second < puzzle.size(); second++) {
                if (first != second
                        && initial - puzzle.number(first) > puzzle.target()
                        && initial - puzzle.number(first) - puzzle.number(second)
                                > puzzle.target()) {
                    return new int[] {first, second};
                }
            }
        }
        return null;
    }

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AtomicLong nowMillis = new AtomicLong(10_000L);
            BrainHammerSession session = new BrainHammerSession(nowMillis::get);
            BrainHammer game = new BrainHammer(session, new Random(42));
            try {
                checkAllTowerSizes(game);
                game.startGame(2);
                check(session.difficulty() == NumberPuzzle.Difficulty.HARD,
                        "공개 시작 API의 어려움 선택 반영");
                game.startGame(0);
                check(session.difficulty() == NumberPuzzle.Difficulty.EASY,
                        "공개 시작 API의 쉬움 선택 반영");
                boolean invalidLevelRejected = false;
                try {
                    game.startGame(3);
                } catch (IllegalArgumentException expected) {
                    invalidLevelRejected = true;
                }
                check(invalidLevelRejected, "지원하지 않는 공개 시작 난이도 거부");
                long deadlineMillis = session.deadlineMillis();
                for (int round = 0; round < 2; round++) {
                    solve(game);
                    check(session.correctAnswers() == round + 1, "UI 정답을 세션에 전달");
                    check(session.deadlineMillis() == deadlineMillis,
                            "UI 정답 뒤에도 고정 마감 시각 유지");
                    if (round == 0) {
                        check(((JLabel) get(game, "stats")).getText().contains("단계 정답 1/2"),
                                "UI 단계별 누적 정답 표시");
                    } else {
                        check(((JLabel) get(game, "hint")).getText().contains("단계 정답 2개"),
                                "UI 두 정답 승급 안내");
                    }
                    advance(game);
                }
                check(session.difficulty() == NumberPuzzle.Difficulty.NORMAL
                        && session.levelCorrectCount() == 0,
                        "UI 정답 2개 뒤 문제 전환 시 승급");

                settle(game);
                NumberPuzzle puzzle = (NumberPuzzle) get(game, "puzzle");
                for (int i = 1; i < puzzle.size(); i++) {
                    puzzle.remove(i);
                }
                hit(game, "completeHit", 0);
                check((boolean) get(game, "transitioning"), "실패 뒤 입력 잠금");
                advance(game);
                check(session.difficulty() == NumberPuzzle.Difficulty.EASY, "UI 문제 전환 시 강등");

                int[] pair = null;
                for (int attempt = 0; attempt < 20 && pair == null; attempt++) {
                    game.startGame(2);
                    settle(game);
                    puzzle = (NumberPuzzle) get(game, "puzzle");
                    pair = removablePair(puzzle);
                }
                check(pair != null, "연속 타격을 검증할 어려움 문제 생성");
                int first = pair[0];
                int second = pair[1];
                hit(game, "hit", first);
                Object tower = get(game, "tower");
                hit(game, "hit", second);
                check(puzzle.removed(first) && puzzle.removed(second), "연속 입력 반영");
                check(((java.util.List<?>) get(tower, "strikes")).size() == 2, "망치 애니메이션 중첩");
                int sum = puzzle.sum();
                hit(game, "hit", first);
                check(puzzle.sum() == sum, "이미 제거한 블록 중복 입력 차단");

                JPanel panel = (JPanel) tower;
                panel.setSize(700, 600);
                var image = new java.awt.image.BufferedImage(
                        700, 600, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                var graphics = image.createGraphics();
                panel.paint(graphics);
                graphics.dispose();

                int boundaryIndex = -1;
                for (int i = 0; i < puzzle.size(); i++) {
                    if (!puzzle.removed(i)) {
                        boundaryIndex = i;
                        break;
                    }
                }
                check(boundaryIndex >= 0, "마감 시각 입력용 블록 존재");
                int sumAtDeadline = puzzle.sum();
                nowMillis.set(session.deadlineMillis());
                hit(game, "completeHit", boundaryIndex);
                check(!session.isPlaying(), "입력과 겹친 제한 시간 종료");
                check(puzzle.sum() == sumAtDeadline, "마감 시각 입력의 퍼즐 변경 차단");
                check(((java.util.List<?>) get(tower, "strikes")).isEmpty(), "종료 시 애니메이션 정리");
                check(((JLabel) get(game, "stats")).getText().contains("남은 시간 0초"),
                        "종료 상태 표시");
                System.out.println("PASS: BrainHammer session integration, input guards, animation and timeout");
            } catch (Exception exception) {
                throw new RuntimeException(exception);
            } finally {
                game.stopGame();
            }
        });
    }
}
