package brainclassroom.model;

import java.time.LocalDate;
import java.time.Period;
import java.util.Objects;

/** 생년월일 입력과 프로필에서 공유하는 날짜 검증·만 나이 계산. */
public final class BirthDates {
    public static final LocalDate MINIMUM = LocalDate.of(1900, 1, 1);
    public static final LocalDate DEFAULT = LocalDate.of(2018, 1, 1);

    private BirthDates() { }

    public static int age(LocalDate birthday) {
        return ageOn(birthday, LocalDate.now());
    }

    public static int ageOn(LocalDate birthday, LocalDate today) {
        Objects.requireNonNull(birthday, "생년월일");
        Objects.requireNonNull(today, "기준일");
        if (birthday.isBefore(MINIMUM) || birthday.isAfter(today)) {
            throw new IllegalArgumentException("생년월일은 1900년 1월 1일부터 오늘 사이로 선택해 주세요.");
        }
        return Period.between(birthday, today).getYears();
    }
}
