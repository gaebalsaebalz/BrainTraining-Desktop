package brainclassroom.onboarding;

import java.util.List;
import java.time.LocalDate;
import brainclassroom.model.BirthDates;

/** 시작 화면에 쓰는 프로필. 등록 모드에서는 백엔드 사용자 ID를 사용한다. */
public record StudentProfile(String id, String name, int age, String gender, String avatar, LocalDate birthDate) {
    public static final List<String> GENDERS = brainclassroom.model.StudentCard.GENDERS;
    public static final List<String> AVATARS = brainclassroom.model.StudentCard.AVATARS;

    public StudentProfile(String id, String name, int age, String gender, String avatar) {
        this(id, name, age, gender, avatar, null);
    }

    public StudentProfile(String id, String name, LocalDate birthDate, String gender, String avatar) {
        this(id, name, BirthDates.age(birthDate), gender, avatar, birthDate);
    }

    public StudentProfile {
        if (id == null || id.isBlank() || name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("사용자 ID와 이름을 확인해 주세요.");
        }
        if (birthDate != null) age = BirthDates.age(birthDate);
        else if (age < 6 || age > 13) {
            throw new IllegalArgumentException("나이는 6~13세로 선택해 주세요.");
        }
        if (!GENDERS.contains(gender)) {
            throw new IllegalArgumentException("성별과 아바타 선택을 확인해 주세요.");
        }
        brainclassroom.model.MascotStyle.fromAvatar(avatar);
    }
}
