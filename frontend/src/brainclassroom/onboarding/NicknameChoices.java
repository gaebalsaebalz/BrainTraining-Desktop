package brainclassroom.onboarding;

import java.util.List;

/** 키보드 없이 고르는 호칭과 접두사. 완성된 이름은 기존 사용자 이름으로 저장한다. */
public final class NicknameChoices {
    public static final List<String> ROLES = List.of(
            "공주님", "왕자님", "마법사", "신", "용사", "요정", "드래곤", "유니콘",
            "슈퍼히어로", "모험가", "닌자", "해적왕", "우주대장", "발명왕", "게임왕", "수호천사");
    public static final List<String> PREFIXES = List.of(
            "반짝반짝 빛나는", "용감하게 도전하는", "상상력이 넘치는", "호기심이 많은",
            "친구를 아끼는", "웃음이 가득한", "장난기가 넘치는", "승부욕이 불타는",
            "끝까지 해내는", "느긋하게 즐기는", "자도 자도 졸린", "간식을 사랑하는",
            "게임을 좋아하는", "책 속을 여행하는", "춤추기를 좋아하는", "꿈이 큰");

    private NicknameChoices() { }

    public static String combine(String prefix, String role) {
        if (!PREFIXES.contains(prefix) || !ROLES.contains(role)) {
            throw new IllegalArgumentException("호칭과 나를 표현하는 말을 하나씩 골라 주세요.");
        }
        return prefix + " " + role;
    }
}
