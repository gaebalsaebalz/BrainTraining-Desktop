package brainclassroom.frontend;

import brainclassroom.model.BirthDates;
import brainclassroom.model.MascotStyle;
import brainclassroom.model.StudentCard;
import brainclassroom.model.User;
import brainclassroom.model.SessionStatus.Storage.TextFileRepository;
import brainclassroom.onboarding.ProfileService;
import brainclassroom.service.ClassroomService;
import brainclassroom.service.UserService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

final class BirthDateStorageCheck {
    private BirthDateStorageCheck() { }

    static void verify() throws Exception {
        check(BirthDates.ageOn(LocalDate.of(2010, 11, 23), LocalDate.of(2026, 11, 22)) == 15, "age before birthday");
        check(BirthDates.ageOn(LocalDate.of(2010, 11, 22), LocalDate.of(2026, 11, 22)) == 16, "age on birthday");
        reject(() -> BirthDates.age(LocalDate.now().plusDays(1)));
        reject(() -> BirthDates.age(LocalDate.of(1899, 12, 31)));
        var preview = new ProfileService().create("생일친구", BirthDates.DEFAULT, "선택 안 함", "곰");
        check(preview.birthDate().equals(LocalDate.of(2018, 1, 1)), "new profile uses the 2018 birthday default");
        var older = new ProfileService().create("이전생일", LocalDate.of(2010, 1, 1), "선택 안 함", "곰");
        check(older.birthDate().equals(LocalDate.of(2010, 1, 1)), "explicit birthday is not replaced by the new default");

        Path directory = Files.createTempDirectory("birthdate-storage-check-");
        TextFileRepository disk = new TextFileRepository(directory);
        UserService service = new UserService(disk);
        LocalDate today = LocalDate.now();
        check(service.prepareRegistration("자동학년", today.minusYears(10)).getGrade()
                == (today.getMonthValue() < 3 ? 3 : 4), "grade based on birth year without an input field");
        check(service.prepareRegistration("어린친구", today).getGrade() == 1, "young birthday fits existing grade contract");
        check(service.prepareRegistration("큰친구", BirthDates.MINIMUM).getGrade() == 6, "older birthday fits existing grade contract");
        reject(() -> service.prepareRegistration("미래", today.plusDays(1)));
        reject(() -> service.prepareRegistration("과거", BirthDates.MINIMUM.minusDays(1)));
        User old = service.createUser("이전친구", 2);
        // 이전 5필드 형식은 추측한 생일을 추가하지 않고 그대로 읽는다.
        Files.writeString(directory.resolve("student-cards.txt"), "#brainclassroom\tstudent-cards\t1\n"
                + old.getUserId() + "\t0\t8\t선택 안 함\t곰\n");
        StudentCard legacy = disk.loadStudentCards().getFirst();
        check(legacy.age() == 8 && legacy.birthDate() == null, "legacy age and unknown birthday remain intact");

        User player = service.prepareRegistration("새친구", 3);
        StudentCard card = new StudentCard(player, 5, BirthDates.DEFAULT, "여자", MascotStyle.DEFAULT.encode());
        service.saveStudent(card); service.saveStudent(card);
        TextFileRepository reopened = new TextFileRepository(directory);
        check(reopened.loadUsers().size() == 2 && reopened.loadStudentCards().size() == 2, "retry does not duplicate registrations");
        StudentCard restored = reopened.loadStudentCards().stream().filter(item -> item.slot() == 5).findFirst().orElseThrow();
        check(restored.birthDate().equals(BirthDates.DEFAULT) && restored.age() == BirthDates.age(BirthDates.DEFAULT),
                "exact birthday and calculated age survive a fresh repository");
        new ClassroomService(reopened).saveMascot(player.getUserId(), "mascot-v2|black|curly|beret|round");
        restored = new TextFileRepository(directory).loadStudentCards().stream().filter(item -> item.slot() == 5).findFirst().orElseThrow();
        check(restored.birthDate().equals(BirthDates.DEFAULT) && restored.user().getGrade() == 3
                && restored.gender().equals("여자"), "customization preserves birthday and existing grade/gender");
        check(restored.avatar().equals("mascot-v2|black|curly|beret|round"), "customization is saved with the birthday");
        Path file = directory.resolve("student-cards.txt");
        String valid = Files.readString(file);
        Files.writeString(file, valid.replace(BirthDates.DEFAULT.toString(), "2018-02-30"));
        try { reopened.loadStudentCards(); throw new AssertionError("invalid saved date accepted"); }
        catch (java.io.IOException expected) { }
        finally { Files.writeString(file, valid); }
        System.out.println("Birthday storage OK: old records, 2018 default, age boundaries, retry, restart and mascot preservation");
    }

    private static void reject(Runnable action) {
        try { action.run(); throw new AssertionError("invalid birthday accepted"); }
        catch (IllegalArgumentException expected) { }
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
