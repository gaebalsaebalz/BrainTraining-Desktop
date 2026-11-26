package brainclassroom.game;

import java.util.*;

public class RailPuzzleTest {
    private static void check(boolean value) { if (!value) throw new AssertionError(); }
    public static void main(String[] args) {
        Random random = new Random(73);
        for (int count = 1; count <= 3; count++) for (int sample = 0; sample < 1000; sample++) {
            RailPuzzle p = new RailPuzzle(count, random);
            check(p.endSide == (p.startSide + 2) % 4);
            check(RailPuzzle.neighbor(p.start, p.startSide) == -1);
            check(RailPuzzle.neighbor(p.end, p.endSide) == -1);
            check(p.path.size() >= 5 && p.path.size() <= 8);
            check(new HashSet<>(p.path).size() == p.path.size());
            RailPuzzle.Turn[] answers = new RailPuzzle.Turn[9];
            int hidden = 0;
            for (int i = 0; i < 9; i++) if (p.hidden[i]) { hidden++; answers[i] = p.answer(i); }
            check(hidden == count); check(p.accepts(answers)); check(p.solutionCount() == 1);
            checkOnBoard(p.trace(answers));
            check(!p.accepts(new RailPuzzle.Turn[9]));
            for (int i = 0; i < 9; i++) if (p.hidden[i]) {
                RailPuzzle.Turn original = answers[i];
                for (RailPuzzle.Turn turn : RailPuzzle.Turn.values()) if (turn != original) {
                    answers[i] = turn; check(!p.accepts(answers)); checkOnBoard(p.trace(answers));
                }
                answers[i] = original;
            }
        }
        System.out.println("PASS: 3000 rail puzzles, opposite boundaries, hidden counts, unique answers, wrong answers, routes within board");
    }

    private static void checkOnBoard(RailPuzzle.Journey journey) {
        for (RailPuzzle.Position point : journey.points()) {
            check(point.x() >= 0 && point.x() <= 3 && point.y() >= 0 && point.y() <= 3);
        }
    }
}
