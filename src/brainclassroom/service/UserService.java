package brainclassroom.service;

import brainclassroom.model.SessionStatus.Storage.FileRepository;
import brainclassroom.model.SessionStatus.Storage.TextFileRepository;
import brainclassroom.model.User;
import brainclassroom.model.StudentCard;
import brainclassroom.model.BirthDates;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.ArrayList;
import java.util.HashSet;

/** 사용자 등록과 조회를 저장소에 연결한다. */
public class UserService {
    /** 이전 버전의 사용자는 card가 없을 수 있으며 기본 마스코트로 교실에 입장한다. */
    public record StudentSlot(int index, User user, StudentCard card) { }
    private final FileRepository repository;

    public UserService() {
        this(Path.of("data"));
    }

    public UserService(Path dataDirectory) {
        this(new TextFileRepository(dataDirectory));
    }

    public UserService(FileRepository repository) {
        this.repository = Objects.requireNonNull(repository, "사용자 저장소");
    }

    /** 새 ID를 발급하고 저장이 완료된 사용자를 반환한다. */
    public User createUser(String name, int grade) throws IOException {
        return saveRegistration(prepareRegistration(name, grade));
    }

    /** 등록 요청을 만들고 입력을 검증한다. 저장 재시도에는 이 객체를 재사용한다. */
    public User prepareRegistration(String name, int grade) {
        return new User(UUID.randomUUID().toString(), name, grade);
    }

    /** 학년 입력 없이 등록한다. 기존 저장 계약의 학년은 출생연도와 3월 학기 기준으로 보완한다. */
    public User prepareRegistration(String name, LocalDate birthday) {
        LocalDate today = LocalDate.now();
        BirthDates.ageOn(birthday, today);
        int schoolYear = today.getYear() - (today.getMonthValue() < 3 ? 1 : 0);
        int grade = Math.clamp(schoolYear - birthday.getYear() - 6, 1, 6);
        return prepareRegistration(name, grade);
    }

    /** 저장소는 같은 ID와 내용으로 재요청한 등록을 중복 삽입하지 않는다. */
    public User saveRegistration(User user) throws IOException {
        Objects.requireNonNull(user, "등록할 사용자");
        repository.saveUser(user);
        return user;
    }

    /** 저장된 사용자 목록을 읽기 전용으로 반환한다. */
    public List<User> getUsers() throws IOException {
        return List.copyOf(repository.loadUsers());
    }

    /** 저장된 칸은 고정하고, 이전 사용자에게는 남은 칸을 등록 순서로 배정한다. */
    public List<StudentSlot> getStudentSlots() throws IOException {
        List<StudentCard> cards = repository.loadStudentCards();
        var occupied = new HashSet<Integer>();
        cards.forEach(card -> occupied.add(card.slot()));
        var slots = new ArrayList<StudentSlot>();
        int next = 0;
        for (User user : getUsers()) {
            StudentCard card = cards.stream().filter(c -> c.user().getUserId().equals(user.getUserId()))
                    .findFirst().orElse(null);
            if (card != null) {
                slots.add(new StudentSlot(card.slot(), user, card));
            } else {
                while (occupied.contains(next)) next++;
                slots.add(new StudentSlot(next, user, null));
                occupied.add(next++);
            }
        }
        return List.copyOf(slots);
    }

    public StudentCard saveStudent(StudentCard card) throws IOException {
        Objects.requireNonNull(card, "등록할 학원생");
        for (StudentSlot old : getStudentSlots()) {
            boolean sameUser = old.user().getUserId().equals(card.user().getUserId());
            if ((old.index() == card.slot() && !sameUser) || (sameUser && old.index() != card.slot())) {
                throw new IOException("등록 칸의 사용자가 바뀌었어요. 목록을 다시 확인해 주세요.");
            }
        }
        repository.saveStudentCard(card);
        return card;
    }

    /** 사용자 이름이 중복되더라도 ID로 조회한다. */
    public Optional<User> findUser(String userId) throws IOException {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("사용자 ID가 필요합니다.");
        }
        return getUsers().stream().filter(user -> userId.equals(user.getUserId())).findFirst();
    }
}
