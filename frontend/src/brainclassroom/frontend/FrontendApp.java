package brainclassroom.frontend;

import brainclassroom.model.SessionStatus.Storage.FileRepository;
import brainclassroom.model.SessionStatus.Storage.TextFileRepository;
import brainclassroom.onboarding.StarterAssessmentService;
import brainclassroom.service.MeasurementService;
import brainclassroom.service.RotatingShapeGame;
import brainclassroom.service.UserService;
import brainclassroom.service.ClassroomService;
import brainclassroom.model.StudentCard;
import brainclassroom.onboarding.StudentProfile;
import brainclassroom.onboarding.StarterAssessmentStore;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import java.util.function.Supplier;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

public final class FrontendApp {
    private FrontendApp() {
    }

    public static void main(String[] args) {
        if (java.util.Arrays.asList(args).contains("--presentation-demo")) {
            openWindow(OnboardingPanel::presentationDemo);
        } else {
            openWindow(() -> createDefaultContent(defaultDataDirectory()));
        }
    }

    static Path defaultDataDirectory() {
        return Path.of(System.getProperty("user.home"), ".brainclassroom");
    }

    static JComponent createDefaultContent(Path dataDirectory) {
        FileRepository repository = new TextFileRepository(dataDirectory);
        return createContent(repository, new MeasurementService(new RotatingShapeGame(), repository));
    }

    /** 전달받은 저장소로 사용자 선택 화면을 연다. */
    public static void launch(FileRepository repository) {
        openWindow(() -> createContent(repository));
    }

    private static void openWindow(Supplier<JComponent> content) {
        if (GraphicsEnvironment.isHeadless()) {
            System.err.println("GUI 실행에는 데스크톱 디스플레이가 필요합니다. 화면 검증: bash scripts/check.sh");
            System.exit(1);
        }
        brainclassroom.game.GameFonts.install();
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("두뇌 성장 교실");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(content.get());
            new WindowDisplayMode(frame).prepareFixedWindow();
            frame.setVisible(true);
        });
    }

    static JComponent createContent(FileRepository repository) {
        return createContent(repository, null);
    }

    private static JComponent createContent(FileRepository repository, MeasurementService measurement) {
        if (repository == null) {
            return new OnboardingPanel();
        }
        brainclassroom.game.GameFonts.install();
        CardLayout cards = new CardLayout();
        JPanel content = new JPanel(cards);
        content.setPreferredSize(new Dimension(1220, 940));
        UserService users = new UserService(repository);
        StarterAssessmentStore history = new StarterAssessmentStore(repository);
        ClassroomService classroom = new ClassroomService(repository);
        UserSelectionPanel[] selection = new UserSelectionPanel[1];
        Runnable returnToUsers = () -> {
            cards.show(content, "users");
            for (java.awt.Component child : content.getComponents()) {
                if (child != selection[0]) content.remove(child);
            }
            selection[0].reload();
        };
        java.util.function.BiConsumer<StudentCard, Boolean> openStudent = (card, existing) -> {
            for (java.awt.Component child : content.getComponents()) {
                if (child != selection[0]) content.remove(child);
            }
            StudentProfile profile = new StudentProfile(card.user().getUserId(), card.user().getName(),
                    card.age(), card.gender(), card.avatar(), card.birthDate());
            content.add(new OnboardingPanel(StarterAssessmentService::new, null, card.user(), measurement,
                    profile, returnToUsers, history, existing, classroom), "onboarding");
            cards.show(content, "onboarding");
        };
        selection[0] = new UserSelectionPanel(users, (index, student) -> {
            if (student != null) {
                // 옛 사용자 파일에 아바타가 없어도 재등록을 강요하지 않고 기본 캐릭터로 입장한다.
                StudentCard card = student.card() == null ? new StudentCard(student.user(), index,
                        Math.min(13, student.user().getGrade() + 6), "선택 안 함", "곰") : student.card();
                openStudent.accept(card, true);
            } else {
                content.add(new StudentRegistrationPanel(users, index, null,
                        card -> openStudent.accept(card, false), returnToUsers), "registration");
                cards.show(content, "registration");
            }
        });
        content.add(selection[0], "users");
        return content;
    }
}
