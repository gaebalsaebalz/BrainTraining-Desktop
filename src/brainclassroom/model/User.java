package brainclassroom.model;

/** 사용자 정보. ID 생성과 저장은 서비스·저장 계층에서 처리한다.
 * 저장 레코드 필드는 userId, name, grade 순서이며 userId로 식별한다.
 */
public final class User {
    private final String userId;
    private final String name;
    private final int grade;

    /**
     * @param userId 비어 있지 않은 사용자 ID
     * @param name 비어 있지 않은 이름
     * @param grade 초등학교 학년 (1~6)
     * @throws IllegalArgumentException 필수 문자열이 없거나 학년이 범위를 벗어난 경우
     */
    public User(String userId, String name, int grade) {
        if (userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("userId는 비어 있을 수 없습니다.");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("name은 비어 있을 수 없습니다.");
        }
        if (grade < 1 || grade > 6) {
            throw new IllegalArgumentException("grade는 1~6이어야 합니다.");
        }
        this.userId = userId;
        this.name = name;
        this.grade = grade;
    }

    public String getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public int getGrade() {
        return grade;
    }
}
