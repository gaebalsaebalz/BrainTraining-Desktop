package brainclassroom.onboarding;

import java.util.UUID;
import java.time.LocalDate;

/** 현재 실행의 프로필 생성만 담당한다. 성별은 출제·판정에 사용하지 않는다. */
public final class ProfileService {
    public void validate(String name, LocalDate birthDate, String gender, String avatar) {
        new StudentProfile("validation-only", validatedName(name), birthDate, gender, avatar);
    }

    public StudentProfile create(String name, LocalDate birthDate, String gender, String avatar) {
        return new StudentProfile(UUID.randomUUID().toString(), validatedName(name), birthDate, gender, avatar);
    }

    public void validate(String name, int age, String gender, String avatar) {
        new StudentProfile("validation-only", validatedName(name), age, gender, avatar);
    }

    public StudentProfile create(String name, int age, String gender, String avatar) {
        return new StudentProfile(UUID.randomUUID().toString(), validatedName(name), age, gender, avatar);
    }

    private static String validatedName(String name) {
        if (name == null || name.isBlank() || name.strip().length() > 20) {
            throw new IllegalArgumentException("이름은 1~20자로 입력해 주세요.");
        }
        return name.strip();
    }
}
