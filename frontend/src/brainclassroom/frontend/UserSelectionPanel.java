package brainclassroom.frontend;

import brainclassroom.game.ClickFeedback;
import brainclassroom.service.UserService;
import brainclassroom.service.UserService.StudentSlot;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.BiConsumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingWorker;

/** 빈칸 자체가 등록 버튼이며, 등록된 카드는 저장된 위치를 유지한다. */
@SuppressWarnings("serial")
final class UserSelectionPanel extends ChalkboardPanel {
    private final UserService users;
    private final BiConsumer<Integer, StudentSlot> openSlot;
    private final JPanel grid = Ui.panel(new GridLayout(2, 4, 20, 20));
    private final JLabel status = Ui.label(" ", 17, false);
    private final JLabel pageLabel = Ui.label("1 / 1", 17, true);
    private final JButton previous = Ui.button("users-previous", "← 이전", () -> changePage(-1));
    private final JButton next = Ui.button("users-next", "다음 →", () -> changePage(1));
    private final JButton refresh = Ui.button("user-refresh", "새로고침", this::reload);
    private List<StudentSlot> slots = List.of();
    private int page;
    private boolean busy;
    private boolean loaded;

    UserSelectionPanel(UserService users, BiConsumer<Integer, StudentSlot> openSlot) {
        super(new BorderLayout(20, 24));
        this.users = users;
        this.openSlot = openSlot;
        setName("user-selection");
        JPanel heading = Ui.panel(new GridLayout(2, 1, 0, 12));
        JLabel title = Ui.label("학원생을 선택해 주세요", 32, true);
        title.setForeground(new Color(255, 253, 224));
        title.setHorizontalAlignment(JLabel.CENTER);
        JLabel hint = Ui.label("빈칸을 누르면 새로운 학원생을 등록할 수 있어요", 18, false);
        hint.setForeground(new Color(230, 247, 223));
        hint.setHorizontalAlignment(JLabel.CENTER);
        heading.add(title);
        heading.add(hint);
        add(heading, BorderLayout.NORTH);

        grid.setName("student-slots");
        grid.setPreferredSize(new Dimension(1000, 450));
        grid.setMinimumSize(new Dimension(0, 450));
        JPanel body = Ui.panel(new GridBagLayout());
        GridBagConstraints layout = new GridBagConstraints();
        layout.fill = GridBagConstraints.HORIZONTAL;
        layout.weightx = 1;
        body.add(grid, layout);
        add(body, BorderLayout.CENTER);

        JPanel footer = Ui.panel(new BorderLayout(16, 12));
        status.setName("user-status");
        status.setForeground(new Color(255, 253, 224));
        footer.add(status, BorderLayout.NORTH);
        JPanel navigation = Ui.panel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 20, 0));
        pageLabel.setForeground(new Color(255, 253, 224));
        navigation.add(previous);
        navigation.add(pageLabel);
        navigation.add(next);
        footer.add(navigation, BorderLayout.CENTER);
        footer.add(refresh, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
        reload();
    }

    void reload() {
        if (busy) return;
        busy = true;
        status.setText("학원생을 불러오는 중…");
        renderSlots();
        new SwingWorker<List<StudentSlot>, Void>() {
            @Override protected List<StudentSlot> doInBackground() throws Exception {
                return users.getStudentSlots();
            }
            @Override protected void done() {
                busy = false;
                try {
                    slots = get();
                    loaded = true;
                    page = Math.min(page, lastPage());
                    status.setText(" ");
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    loaded = false;
                    status.setText("학원생을 불러오지 못했어요. 새로고침해 주세요.");
                } catch (ExecutionException error) {
                    loaded = false;
                    status.setText("학원생을 불러오지 못했어요. 새로고침해 주세요.");
                }
                renderSlots();
            }
        }.execute();
    }

    private int lastPage() {
        int highest = slots.stream().mapToInt(StudentSlot::index).max().orElse(-1);
        int last = Math.max(0, highest / 8);
        int start = last * 8;
        // 마지막 여덟 칸이 찼으면 등록할 수 있는 다음 페이지를 제공한다.
        return slots.stream().filter(slot -> slot.index() >= start).count() == 8 ? last + 1 : last;
    }

    private void changePage(int direction) {
        page = Math.max(0, Math.min(lastPage(), page + direction));
        renderSlots();
    }

    private void renderSlots() {
        grid.removeAll();
        for (int offset = 0; offset < 8; offset++) {
            int index = page * 8 + offset;
            StudentSlot student = slots.stream().filter(slot -> slot.index() == index).findFirst().orElse(null);
            JButton button = new SlotButton(index, student);
            button.setEnabled(loaded && !busy);
            button.addActionListener(event -> openSlot.accept(index, student));
            grid.add(button);
        }
        previous.setEnabled(loaded && !busy && page > 0);
        next.setEnabled(loaded && !busy && page < lastPage());
        pageLabel.setText((page + 1) + " / " + (lastPage() + 1));
        refresh.setEnabled(!busy);
        grid.revalidate();
        grid.repaint();
    }

    private static final class SlotButton extends ClickFeedback.Button {
        private final boolean empty;

        SlotButton(int index, StudentSlot student) {
            empty = student == null;
            setName("student-slot-" + index);
            setContentAreaFilled(false);
            setBorder(BorderFactory.createEmptyBorder(22, 20, 22, 20));
            setLayout(new BorderLayout(8, 12));
            if (empty) {
                JLabel label = Ui.label("학원생 등록", 24, true);
                label.setName("empty-slot-label-" + index);
                label.setForeground(new Color(255, 249, 189, 135));
                label.setHorizontalAlignment(JLabel.CENTER);
                add(label, BorderLayout.CENTER);
                getAccessibleContext().setAccessibleName((index + 1) + "번 빈칸 · 학원생 등록");
            } else {
                String avatar = student.card() == null ? "곰" : student.card().avatar();
                AvatarBadge badge = new AvatarBadge(avatar);
                badge.setName("student-avatar-" + index);
                add(badge, BorderLayout.CENTER);
                JLabel label = Ui.nameLabel(student.user().getName(), 19, 180);
                label.setName("student-name-" + index);
                label.setHorizontalAlignment(JLabel.CENTER);
                add(label, BorderLayout.SOUTH);
                setToolTipText(student.user().getName() + " · " + student.user().getGrade() + "학년");
                getAccessibleContext().setAccessibleName(student.user().getName() + " · "
                        + brainclassroom.model.MascotStyle.fromAvatar(avatar).description() + " · 선택하기");
            }
        }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (empty) {
                    g.setColor(new Color(255, 249, 189, 125));
                    g.setStroke(new BasicStroke(4, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND,
                            10, new float[] {12, 11}, 0));
                    g.drawRoundRect(8, 8, getWidth() - 17, getHeight() - 17, 24, 24);
                } else {
                    g.setColor(new Color(255, 248, 184));
                    g.fillRoundRect(6, 6, getWidth() - 12, getHeight() - 12, 28, 28);
                }
            } finally {
                g.dispose();
            }
            super.paintComponent(graphics);
        }
    }
}
