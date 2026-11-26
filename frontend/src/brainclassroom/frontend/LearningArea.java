package brainclassroom.frontend;

import java.awt.Color;
import java.util.List;

/** 기획안의 화면용 카탈로그. 서버 공통 타입이나 게임 판정 모델을 대신하지 않는다. */
public record LearningArea(String id, String title, String subtitle, String symbol,
        Color color, String trainingGame, String trainingDescription,
        String measurementGame, String measurementDescription) {
    public LearningArea {
        if (id == null || id.isBlank() || title == null || title.isBlank()
                || subtitle == null || subtitle.isBlank() || symbol == null || symbol.isBlank()
                || color == null || trainingGame == null || trainingGame.isBlank()
                || trainingDescription == null || trainingDescription.isBlank()
                || measurementGame == null || measurementGame.isBlank()
                || measurementDescription == null || measurementDescription.isBlank()) {
            throw new IllegalArgumentException("영역 표시 정보가 필요합니다.");
        }
    }

    public String abilityDescription() {
        return switch (id) {
            case "math" -> "숫자의 크기와 수량을 이해하고, 더하거나 나누어 원하는 답을 찾는 힘이에요.";
            case "logic" -> "주어진 단서를 비교하고 관계와 규칙을 찾아 차근차근 결론을 내리는 힘이에요.";
            case "spatial" -> "모양의 위치와 방향을 살피고, 머릿속에서 돌리거나 이어 보는 힘이에요.";
            case "memory" -> "보고 들은 내용을 기억해 두었다가 필요한 순간 순서대로 떠올리는 힘이에요.";
            case "attention" -> "여러 정보 속에서 필요한 특징을 찾고, 중요한 것에 집중하는 힘이에요.";
            default -> "규칙이 바뀌면 이전 생각에서 벗어나 새로운 방법으로 빠르게 바꾸는 힘이에요.";
        };
    }

    public String mascotAction() {
        return switch (id) {
            case "math" -> "숫자 블록을 들고 수를 세는 마스코트";
            case "logic" -> "물음표 단서를 들고 추리하는 마스코트";
            case "spatial" -> "입체 블록을 들고 방향을 살피는 마스코트";
            case "memory" -> "음표 카드를 들고 기억을 떠올리는 마스코트";
            case "attention" -> "돋보기로 작은 특징을 찾는 마스코트";
            default -> "색과 모양 카드를 바꾸며 분류하는 마스코트";
        };
    }

    public static List<LearningArea> catalog() {
        return List.of(
                new LearningArea("math", "수학능력", "숫자와 친해지는 시간", "1+2", new Color(210, 98, 47),
                        "숫자 블록 망치", "단계별 최대 4·7·9개의 같은 폭 숫자 블록을 눌러 없애고, 남은 숫자의 합을 목표 숫자와 같게 만들어요.",
                        "둘둘 덧샘", "두 묶음을 골라 목표 숫자와 같은 값을 만들어요. 고른 답은 빨간 테두리로 표시되고, 다시 누르면 취소돼요."),
                new LearningArea("logic", "논리추론능력", "차근차근 풀어 보는 규칙", "?", new Color(111, 88, 183),
                        "거짓말쟁이 찾기", "곰과 로봇 인형의 위치·종류·전체 상태 증언을 비교해 거짓말하는 인형을 찾아봐요.",
                        "저울 추리", "저울의 기울기를 살펴보고 가장 무거운 물체를 찾아봐요."),
                new LearningArea("spatial", "공간지각능력", "모양을 돌리고 이어 봐요", "◇", new Color(47, 128, 171),
                        "기차 선로 건설", "3×3 보드의 ? 타일을 고른 뒤 진행 방향 화살표로 선로를 채워, 기차가 있는 입구와 반대편 가장자리의 출구를 이어요.",
                        "회전 도형 판별", "도형을 머릿속으로 돌려 보고 기준과 같은 모양을 찾아봐요."),
                new LearningArea("memory", "기억력", "보고, 기억하고, 떠올려요", "♪·♬", new Color(181, 86, 128),
                        "거꾸로 기억하기", "왼쪽부터 1초마다 하나씩 나타나는 악기와 동물 아이콘을 기억한 뒤, 모두 사라지면 오른쪽부터 거꾸로 눌러요.",
                        "순간 기억", "잠깐 나타났다가 사라지는 숫자나 그림을 같은 순서로 떠올려 봐요."),
                new LearningArea("attention", "주의집중력", "꼼꼼하게 찾는 작은 발견", "◎", new Color(46, 137, 113),
                        "움직이는 도형 찾기", "판 안에서 튕기며 움직이는 도형 중 주어진 색이나 모양을 클릭해 봐요.",
                        "목표 그림 찾기", "비슷한 그림들 사이에서 목표와 똑같은 그림을 찾아봐요."),
                new LearningArea("flexibility", "사고전환능력", "새로운 규칙에도 유연하게", "↔", new Color(164, 121, 34),
                        "장난감 분류 공장", "규칙에 맞는 인형 출구까지 레일을 이어 트레일러를 보내요.",
                        "바뀌는 규칙", "색에서 모양으로! 달라지는 규칙에 맞춰 그림을 분류해 봐요."));
    }
}
