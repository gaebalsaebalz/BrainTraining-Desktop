package brainclassroom.frontend;

import brainclassroom.model.StudentCard;
import brainclassroom.model.User;
import brainclassroom.service.UserService;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.time.LocalDate;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingWorker;

/** 선택한 칸의 등록을 마칠 때만 사용자와 프로필을 함께 저장한다. */
@SuppressWarnings("serial")
final class StudentRegistrationPanel extends ChalkboardPanel {
    private final UserService users;
    private final int slot;
    private final User existing;
    private final Consumer<StudentCard> completed;
    private String selectedName = "";
    private final NicknamePickerPanel nickname;
    private final BirthDatePicker birthday = new BirthDatePicker("register");
    private final JLabel status = Ui.label(" ", 17, false);
    private final MascotCustomizerPanel customizer = new MascotCustomizerPanel(brainclassroom.model.MascotStyle.DEFAULT.encode());
    private final CardLayout pages = new CardLayout();
    private final JPanel body = Ui.panel(pages);
    private final JButton back = Ui.button("register-back", "← 내 소개 수정", () -> pages.show(body, "details"));
    private final JButton save = Ui.button("user-register", "학원생 등록 완료 →", this::save);
    private final JButton cancel;
    private User preparedUser;
    private LocalDate preparedBirthday;
    private StudentCard pending;
    private boolean busy;

    StudentRegistrationPanel(UserService users, int slot, User existing,
            Consumer<StudentCard> completed, Runnable cancelled) {
        super(new BorderLayout(18, 16));
        this.users = users;
        this.slot = slot;
        this.existing = existing;
        this.completed = completed;
        nickname = new NicknamePickerPanel("register", chosen -> {
            selectedName = chosen;
            status.setText(" ");
            pages.show(body, "details");
        });
        cancel = Ui.button("registration-cancel", "← 학원생 선택으로", cancelled);
        setName("student-registration");
        JPanel header = Ui.panel(new BorderLayout(16, 12));
        header.add(ChalkboardPanel.label("학원생 등록", 30), BorderLayout.NORTH);
        header.add(ChalkboardPanel.label((slot + 1) + "번 칸에서 함께할 친구를 소개해 주세요", 18), BorderLayout.CENTER);
        add(header, BorderLayout.NORTH);
        body.add(nickname, "nickname");
        body.add(detailsPage(), "details");
        body.add(avatarPage(), "avatar");
        pages.show(body, existing == null ? "nickname" : "details");
        add(body, BorderLayout.CENTER);
        JPanel footer = Ui.panel(new BorderLayout(16, 12));
        status.setName("registration-status");
        status.setForeground(CHALK);
        footer.add(status, BorderLayout.NORTH);
        footer.add(cancel, BorderLayout.WEST);
        add(footer, BorderLayout.SOUTH);
    }

    private JPanel detailsPage() {
        if (existing != null) {
            selectedName = existing.getName();
        }
        JPanel page = Ui.panel(new BorderLayout(20, 24));
        birthday.setConfirmation("register-next", "확인 →", this::chooseAvatar);
        page.add(birthday, BorderLayout.CENTER);
        if (existing == null) {
            JPanel navigation = Ui.panel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
            navigation.add(Ui.button("register-name-back", "← 이름 다시 고르기", this::chooseName));
            page.add(navigation, BorderLayout.SOUTH);
        }
        return page;
    }

    private void chooseName() {
        if (busy || pending != null || existing != null) return;
        nickname.begin();
        pages.show(body, "nickname");
    }

    private void chooseAvatar() {
        try {
            String requestedName = selectedName;
            if (requestedName.isEmpty() || requestedName.length() > 20) {
                status.setText("호칭과 나를 표현하는 말을 골라 주세요.");
                return;
            }
            if (preparedUser == null || !preparedUser.getName().equals(requestedName)
                    || !birthday.date().equals(preparedBirthday)) {
                preparedUser = existing == null
                        ? users.prepareRegistration(requestedName, birthday.date()) : existing;
                preparedBirthday = birthday.date();
            }
            new StudentCard(preparedUser, slot, birthday.date(), "선택 안 함", customizer.avatar());
            status.setText(" ");
            pages.show(body, "avatar");
        } catch (IllegalArgumentException error) {
            status.setText("이름과 생년월일을 확인해 주세요.");
        }
    }

    private JPanel avatarPage() {
        JPanel page = Ui.panel(new BorderLayout(16, 12));
        page.add(ChalkboardPanel.label("나만의 마스코트를 꾸며 주세요", 26), BorderLayout.NORTH);
        page.add(customizer, BorderLayout.CENTER);
        JPanel bottom = Ui.panel(new BorderLayout(16, 20));
        bottom.add(back, BorderLayout.WEST);
        bottom.add(save, BorderLayout.EAST);
        page.add(bottom, BorderLayout.SOUTH);
        return page;
    }

    private void save() {
        if (busy || preparedUser == null) return;
        if (pending == null) {
            pending = new StudentCard(preparedUser, slot, birthday.date(),
                    "선택 안 함", customizer.avatar());
        }
        busy = true;
        updateButtons();
        status.setText("학원생을 등록하는 중…");
        new SwingWorker<StudentCard, Void>() {
            @Override protected StudentCard doInBackground() throws Exception {
                return users.saveStudent(pending);
            }
            @Override protected void done() {
                busy = false;
                try {
                    completed.accept(get());
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    status.setText("저장하지 못했어요. 등록을 다시 시도해 주세요.");
                } catch (ExecutionException error) {
                    status.setText("저장하지 못했어요. 등록을 다시 시도하거나 목록으로 돌아가 주세요.");
                }
                updateButtons();
            }
        }.execute();
    }

    private void updateButtons() {
        save.setEnabled(!busy);
        save.setText(pending == null || busy ? "학원생 등록 완료 →" : "등록 다시 시도");
        back.setEnabled(!busy && pending == null);
        cancel.setEnabled(!busy);
        customizer.setChoicesEnabled(!busy && pending == null);
    }
}
