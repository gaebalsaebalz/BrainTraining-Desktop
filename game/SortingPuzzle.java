package brainclassroom.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/** 색 또는 인형 모양 규칙으로 트레일러의 장난감을 한 출구에 보내는 순수 퍼즐 모델. */
public final class SortingPuzzle {
    public enum Rule {
        COLOR("색깔"), SHAPE("모양");

        private final String label;

        Rule(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public record Toy(String color, String shape) {
        public Toy {
            if (color == null || color.isBlank() || shape == null || shape.isBlank()) {
                throw new IllegalArgumentException("장난감의 색과 모양이 필요합니다.");
            }
        }
    }

    private static final List<String> COLORS = List.of("빨강", "주황", "초록", "파랑", "보라");
    private static final List<String> SHAPES = List.of("곰인형", "로봇인형");

    private final int difficulty;
    private final Rule rule;
    private final Toy toy;
    private final List<Toy> options;
    private final int correctIndex;

    public SortingPuzzle(int difficulty, Random random) {
        this(difficulty, null, random);
    }

    SortingPuzzle(int difficulty, Rule requestedHardRule, Random random) {
        if (difficulty < 1 || difficulty > 3) {
            throw new IllegalArgumentException("분류 난이도는 1~3이어야 합니다.");
        }
        Objects.requireNonNull(random);
        this.difficulty = difficulty;
        rule = difficulty == 1 ? Rule.COLOR
                : difficulty == 2 ? Rule.SHAPE
                        : requestedHardRule != null ? requestedHardRule
                                : random.nextBoolean() ? Rule.COLOR : Rule.SHAPE;
        List<String> colors = shuffled(COLORS, random).subList(0, 2);
        String targetShape = SHAPES.get(random.nextInt(SHAPES.size()));
        String otherShape = SHAPES.get(1 - SHAPES.indexOf(targetShape));
        correctIndex = random.nextInt(2);

        List<Toy> generated = new ArrayList<>(2);
        generated.add(null);
        generated.add(null);
        if (difficulty == 1) {
            generated.set(0, new Toy(colors.get(0), targetShape));
            generated.set(1, new Toy(colors.get(1), targetShape));
            toy = new Toy(colors.get(correctIndex), targetShape);
        } else if (difficulty == 2) {
            String commonColor = colors.getFirst();
            generated.set(correctIndex, new Toy(commonColor, targetShape));
            generated.set(1 - correctIndex, new Toy(commonColor, otherShape));
            toy = new Toy(commonColor, targetShape);
        } else if (rule == Rule.COLOR) {
            String targetColor = colors.getFirst();
            generated.set(correctIndex, new Toy(targetColor, otherShape));
            generated.set(1 - correctIndex, new Toy(colors.get(1), targetShape));
            toy = new Toy(targetColor, targetShape);
        } else {
            String targetColor = colors.getFirst();
            generated.set(correctIndex, new Toy(colors.get(1), targetShape));
            generated.set(1 - correctIndex, new Toy(targetColor, otherShape));
            toy = new Toy(targetColor, targetShape);
        }
        options = List.copyOf(generated);
    }

    public int difficulty() {
        return difficulty;
    }

    public Rule rule() {
        return rule;
    }

    public Toy toy() {
        return toy;
    }

    public List<Toy> options() {
        return options;
    }

    public int correctIndex() {
        return correctIndex;
    }

    public boolean isCorrect(int optionIndex) {
        if (optionIndex < 0 || optionIndex >= options.size()) {
            throw new IllegalArgumentException("인형 출구 번호를 확인해 주세요.");
        }
        Toy option = options.get(optionIndex);
        return rule == Rule.COLOR ? option.color().equals(toy.color())
                : option.shape().equals(toy.shape());
    }

    private static <T> List<T> shuffled(List<T> values, Random random) {
        List<T> copy = new ArrayList<>(values);
        Collections.shuffle(copy, random);
        return copy;
    }
}
