package brainclassroom.frontend;

import brainclassroom.game.GameFonts;

import brainclassroom.game.ClickFeedback;

import static brainclassroom.frontend.RobotPreview.Command;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

/** 규칙 로봇 훈련 화면. EDT에서 로컬 동작을 재생하고 명령을 편집한다. */
public final class RuleRobotPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final int STEP_DELAY_MILLIS = 550;

    @SuppressWarnings("serial") // 이 화면의 재생 상태는 저장하지 않는다.
    private final RobotPreview preview = new RobotPreview();
    private final Board map = new Board();
    private final DefaultListModel<Command> program = new DefaultListModel<>();
    private final JList<Command> sequence = new JList<>(program);
    private final JLabel feedback = Ui.label("아래 버튼으로 첫 명령을 넣어 보세요.", 15, FrontendUi.DARK_MUTED);
    private final JPanel palette = Ui.panel(new FlowLayout(FlowLayout.LEFT, 6, 3));
    private final JCheckBox advanced = new ClickFeedback.CheckBox("확장 명령 보기");
    private final JButton run = button("▶  실행", true);
    private final JButton up = button("위로", false);
    private final JButton down = button("아래로", false);
    private final JButton delete = button("삭제", false);
    private final Timer timer = new Timer(STEP_DELAY_MILLIS, e -> playStep());

    private int nextCommand;
    private boolean repeatingStep;
    private boolean running;

    public RuleRobotPanel() {
        super(new BorderLayout(0, 16));
        setBackground(FrontendUi.DARK_BG);
        setBorder(new EmptyBorder(22, 26, 20, 26));

        add(createTopHeader(), BorderLayout.NORTH);

        JPanel middle = Ui.panel(new BorderLayout(16, 0));
        middle.add(map);
        middle.add(createEditorPanel(), BorderLayout.EAST);
        add(middle);

        add(createBottomControls(), BorderLayout.SOUTH);
        addHierarchyListener(e -> {
            if (running && !isShowing()) {
                stop("다시 실행하면 출발점에서 시작해요.", FrontendUi.DARK_MUTED);
            }
        });
        updateControls();
    }

    private JPanel createTopHeader() {
        JPanel top = Ui.panel(new BorderLayout(0, 12));
        JPanel status = Ui.panel(new BorderLayout());
        status.add(Ui.label("논리추론능력   /   훈련", 14, FrontendUi.DARK_MUTED), BorderLayout.WEST);
        status.add(Ui.label("예시 지도 · 기록 미저장", 13, FrontendUi.DARK_MUTED), BorderLayout.EAST);
        top.add(status, BorderLayout.NORTH);

        JPanel heading = Ui.panel(new BorderLayout(0, 4));
        heading.add(Ui.label("규칙 로봇", 32, Color.WHITE), BorderLayout.NORTH);
        heading.add(Ui.label("장애물을 피해 깃발에 도착하도록 명령을 순서대로 놓아요.", 17, FrontendUi.DARK_MINT));
        top.add(heading);
        return top;
    }

    private JPanel createEditorPanel() {
        JPanel editor = Ui.panel(new BorderLayout(0, 10));
        editor.setPreferredSize(new Dimension(208, 250));
        editor.add(Ui.label("내 명령 순서", 17, Color.WHITE), BorderLayout.NORTH);

        sequence.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        sequence.setBackground(FrontendUi.DARK_BOARD);
        sequence.setForeground(Color.WHITE);
        sequence.setSelectionBackground(FrontendUi.DARK_MINT);
        sequence.setSelectionForeground(FrontendUi.DARK_BG);
        sequence.setFont(GameFonts.at(15f));
        sequence.setFixedCellHeight(34);
        sequence.setCellRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean selected, boolean focus) {
                return super.getListCellRendererComponent(
                        list, "  " + (index + 1) + ".   " + value, index, selected, focus);
            }
        });
        sequence.getAccessibleContext().setAccessibleName("내 명령 순서");
        sequence.addListSelectionListener(e -> updateControls());

        JScrollPane scroll = new JScrollPane(sequence);
        scroll.setBorder(BorderFactory.createLineBorder(FrontendUi.DARK_LINE));
        editor.add(scroll);

        JPanel tools = Ui.panel(new GridLayout(1, 3, 5, 0));
        for (JButton button : List.of(up, down, delete)) {
            tools.add(button);
        }
        up.addActionListener(e -> moveSelected(-1));
        down.addActionListener(e -> moveSelected(1));
        delete.addActionListener(e -> deleteSelected());
        editor.add(tools, BorderLayout.SOUTH);
        return editor;
    }

    private JPanel createBottomControls() {
        JPanel bottom = Ui.panel(new BorderLayout(0, 8));
        JPanel commands = Ui.panel(new BorderLayout(0, 4));
        JPanel paletteHeader = Ui.panel(new BorderLayout());
        paletteHeader.add(Ui.label("명령 블록", 17, Color.WHITE), BorderLayout.WEST);

        advanced.setOpaque(false);
        advanced.setForeground(FrontendUi.DARK_MUTED);
        advanced.addActionListener(e -> fillPalette());
        paletteHeader.add(advanced, BorderLayout.EAST);

        commands.add(paletteHeader, BorderLayout.NORTH);
        commands.add(palette);
        fillPalette();
        bottom.add(commands, BorderLayout.NORTH);

        JPanel playback = Ui.panel(new BorderLayout(12, 0));
        playback.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, FrontendUi.DARK_LINE),
                new EmptyBorder(10, 0, 0, 0)));
        playback.add(feedback);
        run.addActionListener(e -> {
            if (running) {
                stop("멈췄어요. 다시 실행하면 출발점에서 시작해요.", FrontendUi.DARK_MUTED);
            } else {
                start();
            }
        });
        playback.add(run, BorderLayout.EAST);
        bottom.add(playback, BorderLayout.SOUTH);
        return bottom;
    }

    private void fillPalette() {
        palette.removeAll();
        for (Command cmd : Command.values()) {
            if (!advanced.isSelected() && (cmd == Command.IF_CLEAR || cmd == Command.TWICE)) {
                continue;
            }
            JButton button = button(cmd.toString(), false);
            button.addActionListener(e -> {
                program.addElement(cmd);
                selectIndex(program.size() - 1);
                edited();
            });
            palette.add(button);
        }
        palette.revalidate();
        palette.repaint();
    }

    private void moveSelected(int delta) {
        int index = sequence.getSelectedIndex();
        int target = index + delta;
        if (index < 0 || running || target < 0 || target >= program.size()) {
            return;
        }
        Command cmd = program.remove(index);
        program.add(target, cmd);
        selectIndex(target);
        edited();
    }

    private void deleteSelected() {
        int index = sequence.getSelectedIndex();
        if (index < 0 || running) {
            return;
        }
        program.remove(index);
        if (!program.isEmpty()) {
            selectIndex(Math.min(index, program.size() - 1));
        }
        edited();
    }

    private void selectIndex(int index) {
        sequence.setSelectedIndex(index);
        sequence.ensureIndexIsVisible(index);
    }

    private void edited() {
        preview.reset();
        map.repaint();
        feedback.setForeground(FrontendUi.DARK_MUTED);
        feedback.setText(program.isEmpty() ? "명령 블록을 눌러 추가해요." : "명령을 더 넣거나 실행해 보세요.");
        updateControls();
    }

    private void updateControls() {
        int selected = sequence.getSelectedIndex();
        up.setEnabled(!running && selected > 0);
        down.setEnabled(!running && selected >= 0 && selected + 1 < program.size());
        delete.setEnabled(!running && selected >= 0);
        run.setEnabled(!program.isEmpty());
        sequence.setEnabled(!running);
        advanced.setEnabled(!running);
        for (Component button : palette.getComponents()) {
            button.setEnabled(!running);
        }
    }

    private void start() {
        preview.reset();
        map.repaint();
        nextCommand = 0;
        repeatingStep = false;
        running = true;
        run.setText("■  멈추기");
        feedback.setForeground(FrontendUi.DARK_MINT);
        feedback.setText("출발! 순서대로 움직여요.");
        sequence.clearSelection();
        updateControls();
        timer.start();
    }

    private void playStep() {
        if (!running) {
            return;
        }
        int index = nextCommand;
        selectIndex(index);
        Command cmd = program.get(index);
        RobotPreview.Step step = preview.step(cmd);
        map.repaint();

        String prefix = (index + 1) + "번째 · " + cmd + "   ";
        switch (step) {
            case OBSTACLE -> stop(prefix + "앞에 장애물이 있어요. 이 명령을 고쳐 보세요.", FrontendUi.DARK_CORAL);
            case EDGE -> stop(prefix + "지도 밖으로 나가요. 방향을 바꿔 보세요.", FrontendUi.DARK_CORAL);
            case AT_FLAG -> stop(prefix + "깃발에 도착했어요!", FrontendUi.DARK_MINT);
            default -> {
                feedback.setText(prefix + (step == RobotPreview.Step.SKIPPED
                        ? "앞이 막혀서 건너뛰었어요."
                        : "실행 중"));
                if (cmd == Command.TWICE && !repeatingStep) {
                    repeatingStep = true;
                } else {
                    repeatingStep = false;
                    nextCommand++;
                }
                if (nextCommand == program.size()) {
                    stop(prefix + "명령이 끝났어요. 깃발까지 이어 보세요.", FrontendUi.DARK_GOLD);
                }
            }
        }
    }

    private void stop(String message, Color color) {
        timer.stop();
        running = false;
        run.setText("▶  실행");
        feedback.setForeground(color);
        feedback.setText(message);
        updateControls();
    }

    private final class Board extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int CELL_PX = 64;
        private static final Color TILE_COLOR = new Color(0x22354B);
        private static final Color HATCH_COLOR = new Color(0x71829A);

        Board() {
            setBackground(FrontendUi.DARK_BOARD);
            setPreferredSize(new Dimension(420, 324));
            setBorder(BorderFactory.createLineBorder(FrontendUi.DARK_LINE));
            getAccessibleContext().setAccessibleName("로봇 지도. 민트색 로봇, 빗금 장애물, 노란 깃발");
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int size = Math.min((getWidth() - 24) / preview.columns(), (getHeight() - 24) / preview.rows());
                if (size <= 0) {
                    return;
                }
                g.translate((getWidth() - size * preview.columns()) / 2,
                        (getHeight() - size * preview.rows()) / 2);
                g.scale(size / (double) CELL_PX, size / (double) CELL_PX);

                for (int row = 0; row < preview.rows(); row++) {
                    for (int col = 0; col < preview.columns(); col++) {
                        paintCell(g, col, row);
                    }
                }
                paintRobot(g);
            } finally {
                g.dispose();
            }
        }

        private void paintCell(Graphics2D g, int col, int row) {
            int x = col * CELL_PX;
            int y = row * CELL_PX;
            char cell = preview.cell(col, row);
            g.setColor(cell == '#' ? FrontendUi.DARK_LINE : TILE_COLOR);
            g.fillRoundRect(x + 2, y + 2, 60, 60, 9, 9);
            if (cell == '#') {
                g.setColor(HATCH_COLOR);
                g.setStroke(new BasicStroke(3));
                for (int k = 0; k < 3; k++) {
                    g.drawLine(x + 12 + k * 10, y + 39, x + 32 + k * 10, y + 19);
                }
            } else if (cell == 'F') {
                g.setColor(FrontendUi.DARK_GOLD);
                g.fillRect(x + 23, y + 14, 3, 37);
                g.fillPolygon(new int[]{x + 26, x + 47, x + 26}, new int[]{y + 14, y + 21, y + 29}, 3);
            } else if (cell == 'S') {
                g.setColor(FrontendUi.DARK_MUTED);
                g.drawOval(x + 21, y + 21, 22, 22);
            }
        }

        private void paintRobot(Graphics2D g) {
            g.translate(preview.x() * CELL_PX + CELL_PX / 2, preview.y() * CELL_PX + CELL_PX / 2);
            g.rotate(preview.direction() * Math.PI / 2);
            g.setColor(FrontendUi.DARK_MINT);
            g.fillRoundRect(-17, -13, 34, 29, 10, 10);
            g.fillPolygon(new int[]{-6, 0, 6}, new int[]{-16, -23, -16}, 3);
            g.setColor(FrontendUi.DARK_BG);
            g.fillRoundRect(-12, -7, 24, 11, 5, 5);
            g.setColor(Color.WHITE);
            g.fillOval(-8, -4, 4, 4);
            g.fillOval(4, -4, 4, 4);
        }
    }

    private static JButton button(String title, boolean primary) {
        JButton button = new ClickFeedback.Button(title);
        button.setBackground(primary ? FrontendUi.DARK_MINT : FrontendUi.DARK_BOARD);
        button.setForeground(primary ? FrontendUi.DARK_BG : Color.WHITE);
        button.setFont(GameFonts.at(15f));
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(FrontendUi.DARK_LINE),
                new EmptyBorder(7, 12, 7, 12)));
        return button;
    }

    public static void main(String[] args) {
        FrontendUi.showPreview("규칙 로봇 · 예시 동작 미리보기", RuleRobotPanel::new,
                840, 650, new Dimension(720, 560));
    }
}
