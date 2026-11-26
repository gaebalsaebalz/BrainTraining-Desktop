package brainclassroom.model;

import java.util.List;
import java.util.Objects;
import java.time.LocalDate;

/** 사용자 선택 화면의 고정 칸과 등록을 마친 프로필. */
public record StudentCard(User user, int slot, int age, String gender, String avatar, LocalDate birthDate) {
    public static final List<String> GENDERS = List.of("선택 안 함", "여자", "남자");
    public static final List<String> AVATARS = List.of("곰", "토끼", "고양이", "여우");

    /** 생년월일이 없는 이전 저장 파일과 호출을 유지한다. */
    public StudentCard(User user, int slot, int age, String gender, String avatar) {
        this(user, slot, age, gender, avatar, null);
    }

    public StudentCard(User user, int slot, LocalDate birthDate, String gender, String avatar) {
        this(user, slot, BirthDates.age(birthDate), gender, avatar, birthDate);
    }

    public StudentCard {
        Objects.requireNonNull(user, "학원생");
        if (slot < 0) throw new IllegalArgumentException("등록 칸을 확인해 주세요.");
        if (birthDate != null) age = BirthDates.age(birthDate);
        else if (age < 6 || age > 13) throw new IllegalArgumentException("나이는 6~13세로 선택해 주세요.");
        if (!GENDERS.contains(gender)) {
            throw new IllegalArgumentException("성별과 아바타 선택을 확인해 주세요.");
        }
        MascotStyle.fromAvatar(avatar);
    }
}
