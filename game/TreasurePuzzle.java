package brainclassroom.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/** 움직이는 도형 중 색·모양 조건에 맞는 대상이 정확히 하나인 주의집중 퍼즐. */
public final class TreasurePuzzle {
    public enum Rule {
        COLOR("색"), SHAPE("모양");

        private final String label;

        Rule(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum TreasureColor {
        RED("빨강"), ORANGE("주황"), GREEN("초록"), BLUE("파랑"), PURPLE("보라"), PINK("분홍");

        private final String label;

        TreasureColor(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum TreasureShape {
        STAR("별"), DIAMOND("보석"), CIRCLE("동그라미"), TRIANGLE("삼각형"), HEART("하트"), HEXAGON("육각형");

        private final String label;

        TreasureShape(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public record Treasure(TreasureColor color, TreasureShape shape) {
        public Treasure {
            Objects.requireNonNull(color);
            Objects.requireNonNull(shape);
        }
    }

    private final int level;
    private final Rule rule;
    private final Treasure target;
    private final List<Treasure> treasures;
    private final int correctIndex;

    public TreasurePuzzle(int level, Random random) {
        if (level < 1 || level > 3) {
            throw new IllegalArgumentException("난이도는 1~3이어야 합니다.");
        }
        Objects.requireNonNull(random);
        this.level = level;
        rule = switch (level) {
            case 1 -> Rule.COLOR;
            case 2 -> Rule.SHAPE;
            case 3 -> random.nextBoolean() ? Rule.COLOR : Rule.SHAPE;
            default -> throw new IllegalStateException();
        };
        target = new Treasure(pick(TreasureColor.values(), random), pick(TreasureShape.values(), random));
        int count = switch (level) {
            case 1 -> 6;
            case 2 -> 9;
            case 3 -> 12;
            default -> throw new IllegalStateException();
        };

        List<Treasure> values = new ArrayList<>();
        values.add(target);
        List<TreasureColor> otherColors = without(TreasureColor.values(), target.color(), random);
        List<TreasureShape> otherShapes = without(TreasureShape.values(), target.shape(), random);
        int similarDistractors = switch (level) {
            case 1 -> 1;
            case 2 -> 2;
            case 3 -> 4;
            default -> throw new IllegalStateException();
        };
        for (int index = 0; index < similarDistractors; index++) {
            values.add(rule == Rule.COLOR
                    ? new Treasure(otherColors.get(index), target.shape())
                    : new Treasure(target.color(), otherShapes.get(index)));
        }
        List<Treasure> pool = allTreasures();
        Collections.shuffle(pool, random);
        for (Treasure candidate : pool) {
            if (values.size() == count) {
                break;
            }
            if (!matches(candidate) && !values.contains(candidate)) {
                values.add(candidate);
            }
        }
        if (values.size() != count) {
            throw new IllegalStateException("보물 문제를 만들 수 없습니다.");
        }
        Collections.shuffle(values, random);
        treasures = List.copyOf(values);
        correctIndex = treasures.indexOf(target);
    }

    public int level() {
        return level;
    }

    public Rule rule() {
        return rule;
    }

    public Treasure target() {
        return target;
    }

    public List<Treasure> treasures() {
        return treasures;
    }

    public int correctIndex() {
        return correctIndex;
    }

    /** 난이도가 높을수록 도형이 더 빠르게 움직인다. */
    public int speedPixelsPerSecond() {
        return switch (level) {
            case 1 -> 70;
            case 2 -> 95;
            case 3 -> 125;
            default -> throw new IllegalStateException();
        };
    }

    public boolean matches(Treasure treasure) {
        Objects.requireNonNull(treasure);
        return switch (rule) {
            case COLOR -> treasure.color() == target.color();
            case SHAPE -> treasure.shape() == target.shape();
        };
    }

    public boolean isCorrect(int index) {
        if (index < 0 || index >= treasures.size()) {
            throw new IllegalArgumentException("보물 번호를 확인해 주세요.");
        }
        return index == correctIndex;
    }

    public String conditionText() {
        return switch (rule) {
            case COLOR -> target.color().label() + " 도형을 클릭해요";
            case SHAPE -> target.shape().label() + " 모양을 클릭해요";
        };
    }

    private static List<Treasure> allTreasures() {
        List<Treasure> result = new ArrayList<>();
        for (TreasureColor color : TreasureColor.values()) {
            for (TreasureShape shape : TreasureShape.values()) {
                result.add(new Treasure(color, shape));
            }
        }
        return result;
    }

    private static <T> T pick(T[] values, Random random) {
        return values[random.nextInt(values.length)];
    }

    private static <T> List<T> without(T[] values, T excluded, Random random) {
        List<T> result = new ArrayList<>();
        for (T value : values) {
            if (!value.equals(excluded)) {
                result.add(value);
            }
        }
        Collections.shuffle(result, random);
        return result;
    }
}
