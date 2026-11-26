package brainclassroom.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/** 악기와 동물 아이콘의 순서를 보고 오른쪽부터 입력하는 기억 퍼즐. */
public final class ReverseMemoryPuzzle {
    /** 화면에 직접 그리는 기억 아이콘 종류. */
    public enum MemoryIcon {
        DRUM("북", true),
        TRUMPET("나팔", true),
        BELL("종", true),
        GUITAR("기타", true),
        DOG("강아지", false),
        CAT("고양이", false),
        COW("소", false),
        DUCK("오리", false);

        private final String displayName;
        private final boolean instrument;

        MemoryIcon(String displayName, boolean instrument) {
            this.displayName = displayName;
            this.instrument = instrument;
        }

        public String displayName() {
            return displayName;
        }

        public boolean instrument() {
            return instrument;
        }
    }

    private final List<MemoryIcon> sequence;
    private final List<MemoryIcon> answer;
    private final List<MemoryIcon> choices;

    public ReverseMemoryPuzzle(int difficulty, Random random) {
        Objects.requireNonNull(random);
        int length = switch (difficulty) {
            case 1 -> 3;
            case 2 -> 4;
            case 3 -> 6;
            default -> throw new IllegalArgumentException(
                    "기억 게임 난이도는 1~3이어야 합니다.");
        };
        int usedIconCount = difficulty + 1;
        int choiceCount = difficulty == 3 ? 6 : 4;
        List<MemoryIcon> instruments = iconsByCategory(true);
        List<MemoryIcon> animals = iconsByCategory(false);
        Collections.shuffle(instruments, random);
        Collections.shuffle(animals, random);

        List<MemoryIcon> usedIcons = new ArrayList<>();
        usedIcons.add(instruments.getFirst());
        usedIcons.add(animals.getFirst());
        List<MemoryIcon> remaining = new ArrayList<>(List.of(MemoryIcon.values()));
        remaining.removeAll(usedIcons);
        Collections.shuffle(remaining, random);
        while (usedIcons.size() < usedIconCount) {
            usedIcons.add(remaining.removeFirst());
        }
        Collections.shuffle(usedIcons, random);

        List<MemoryIcon> generated = new ArrayList<>(usedIcons);
        while (generated.size() < length) {
            generated.add(usedIcons.get(random.nextInt(usedIcons.size())));
        }
        Collections.shuffle(generated, random);
        if (isPalindrome(generated)) {
            int differentIndex = 1;
            while (generated.get(differentIndex) == generated.getFirst()) {
                differentIndex++;
            }
            Collections.swap(generated, 0, differentIndex);
        }
        sequence = List.copyOf(generated);

        List<MemoryIcon> reversed = new ArrayList<>(sequence);
        Collections.reverse(reversed);
        answer = List.copyOf(reversed);

        List<MemoryIcon> generatedChoices = new ArrayList<>(
                EnumSet.copyOf(usedIcons));
        List<MemoryIcon> distractors = new ArrayList<>(List.of(MemoryIcon.values()));
        distractors.removeAll(generatedChoices);
        Collections.shuffle(distractors, random);
        while (generatedChoices.size() < choiceCount) {
            generatedChoices.add(distractors.removeFirst());
        }
        Collections.shuffle(generatedChoices, random);
        if (generatedChoices.size() != choiceCount) {
            throw new IllegalStateException(
                    "기억 게임 선택지 수가 난이도 규칙과 다릅니다.");
        }
        choices = List.copyOf(generatedChoices);
    }

    private static List<MemoryIcon> iconsByCategory(boolean instrument) {
        List<MemoryIcon> icons = new ArrayList<>();
        for (MemoryIcon icon : MemoryIcon.values()) {
            if (icon.instrument() == instrument) {
                icons.add(icon);
            }
        }
        return icons;
    }

    private static boolean isPalindrome(List<MemoryIcon> memoryIcons) {
        for (int index = 0; index < memoryIcons.size() / 2; index++) {
            if (memoryIcons.get(index) != memoryIcons.get(memoryIcons.size() - 1 - index)) {
                return false;
            }
        }
        return true;
    }

    public List<MemoryIcon> sequence() {
        return sequence;
    }

    public List<MemoryIcon> answer() {
        return answer;
    }

    public List<MemoryIcon> choices() {
        return choices;
    }

    public boolean matches(List<MemoryIcon> submitted) {
        return submitted != null && answer.equals(submitted);
    }
}
