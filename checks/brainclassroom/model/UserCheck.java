package brainclassroom.model;

/** 외부 테스트 라이브러리 없이 실행하는 생성자 경계값 검사. */
public final class UserCheck {
    public static void main(String[] args) {
        for (int grade = 1; grade <= 6; grade++) {
            User user = new User("user-" + grade, "홍길동", grade);
            if (!user.getUserId().equals("user-" + grade)
                    || !user.getName().equals("홍길동")
                    || user.getGrade() != grade) {
                throw new AssertionError("생성자 입력과 getter 결과가 다릅니다.");
            }
        }

        for (String invalid : new String[] {null, "", " ", "\t\n"}) {
            expectInvalid(() -> new User(invalid, "홍길동", 3));
            expectInvalid(() -> new User("user-1", invalid, 3));
        }
        for (int invalidGrade : new int[] {Integer.MIN_VALUE, 0, 7, Integer.MAX_VALUE}) {
            expectInvalid(() -> new User("user-1", "홍길동", invalidGrade));
        }

        // 이름이 같아도 서로 다른 ID를 그대로 보존한다.
        User first = new User("user-1", "홍길동", 3);
        User second = new User("user-2", "홍길동", 3);
        if (first.getUserId().equals(second.getUserId())) {
            throw new AssertionError("다른 사용자 ID가 구분되지 않습니다.");
        }
        System.out.println("PASS: valid grades, getters, required strings, invalid grades, distinct IDs");
    }

    private static void expectInvalid(Runnable operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("잘못된 입력이 거부되지 않았습니다.");
    }
}
