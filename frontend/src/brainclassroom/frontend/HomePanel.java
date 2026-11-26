package brainclassroom.frontend;

import brainclassroom.game.GameFonts;

import brainclassroom.game.ClickFeedback;
import brainclassroom.game.GameTheme;

import java.awt.BorderLayout;
import brainclassroom.onboarding.StudentProfile;
import brainclassroom.onboarding.AssessmentResult;
import java.util.Optional;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.Scrollable;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static brainclassroom.frontend.Ui.label;
import static brainclassroom.frontend.Ui.panel;

/** 화면 선택만 관리한다. 회차·채점·시간·저장은 백엔드 서비스가 담당한다. */
@SuppressWarnings("serial") // 화면 인스턴스는 직렬화·영구 저장하지 않는다.
public final class HomePanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final JPanel detailPanel = new JPanel();
    private final JLabel sectionTitle = label("오늘은 어떤 힘을 키워 볼까요?", 23, true);
    private final JLabel sectionDescription = label("좋아하는 분야를 골라 천천히 연습해 보세요.", 14, false);
    private Consumer<LearningArea> areaHandler;
    private Runnable customizeAction;
    private final JButton customize = Ui.button("customize-mascot", "마스코트 꾸미기", () -> { if (customizeAction != null) customizeAction.run(); });
    private final JPanel hero = new JPanel(new BorderLayout(20, 12));
    private final JPanel learning = panel(new BorderLayout(20, 16));
    private final JPanel grid = panel(new GridLayout(3, 2, 14, 14));
    private final JPanel header = panel(new BorderLayout(12, 12));
    private final JPanel navigation = panel(new GridLayout(1, 2, 8, 0));
    private final List<WrappingLabel> heroLabels = new ArrayList<>();
    private final List<WrappingLabel> cardLabels = new ArrayList<>();
    private final List<WrappingLabel> detailLabels = new ArrayList<>();
    private JPanel body;
    private JPanel heroCopy;
    private RadarChart radar;
    private int contentWidth = -1;
    private LearningArea selectedArea = LearningArea.catalog().getFirst();
    private final Optional<StudentProfile> profile;
    private final Optional<AssessmentResult> assessmentResult;

    public HomePanel() {
        this(Optional.empty(), Optional.empty());
    }

    public HomePanel(StudentProfile profile, AssessmentResult result) {
        this(Optional.of(profile), Optional.of(result));
    }

    HomePanel(StudentProfile profile, Optional<AssessmentResult> result) {
        this(Optional.of(profile), result);
    }

    private HomePanel(Optional<StudentProfile> profile, Optional<AssessmentResult> result) {
        this.profile = profile;
        this.assessmentResult = result;
        if (!SwingUtilities.isEventDispatchThread()) {
            throw new IllegalStateException("화면은 EDT에서 생성해야 합니다.");
        }
        setLayout(new BorderLayout(16, 16));
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        setPreferredSize(new Dimension(1220, 940));
        setBackground(Ui.BACKGROUND);
        add(createHeader(), BorderLayout.NORTH);
        body = createBody();
        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        add(scroll, BorderLayout.CENTER);
        updateSelection();
    }

    private JPanel createHeader() {
        JPanel brand = panel(new GridLayout(2, 1, 0, 5));
        brand.add(label("뇌가 말랑말랑해지는 시간!", 25, true));
        brand.add(label("매일 만나는 작은 생각 놀이터", 13, false));
        header.add(brand, BorderLayout.WEST);
        header.add(navigation, BorderLayout.EAST);
        return header;
    }

    void addStarterAssessment(Runnable openTest) {
        navigation.add(Ui.button("open-starter-test", "시작 테스트", openTest));
    }

    void addStudentSelection(Runnable selectStudent) {
        navigation.add(Ui.button("home-users", "학원생 선택", selectStudent));
    }

    private JPanel createBody() {
        JPanel body = new ScrollBody();
        hero.setBackground(new Color(224, 236, 216));
        hero.setPreferredSize(new Dimension(1000, 280));
        hero.setBorder(BorderFactory.createEmptyBorder(24, 26, 24, 26));
        heroCopy = new JPanel();
        heroCopy.setLayout(new BoxLayout(heroCopy, BoxLayout.Y_AXIS));
        heroCopy.setOpaque(false);
        heroCopy.add(label("생각이 자라는 하루", 13, true));
        heroCopy.add(Box.createVerticalStrut(12));
        heroCopy.add(heroText(profile.map(value -> Ui.honorificName(value.name()) + "의 생각 놀이터").orElse("놀면서 배우고, 한 뼘 더 자라요"), 25, true));
        heroCopy.add(Box.createVerticalStrut(10));
        heroCopy.add(heroText("6가지 생각의 힘을 재미있는 게임으로 만나 보세요.", 15, false));
        heroCopy.add(Box.createVerticalStrut(12));
        assessmentResult.ifPresent(result -> {
            heroCopy.add(heroText("이번 풀이의 강점: " + result.strengthTitles(), 16, false));
            heroCopy.add(Box.createVerticalStrut(8));
            heroCopy.add(heroText("함께 연습할 분야: " + result.practiceTitles(), 16, false));
        });
        if (profile.isPresent() && assessmentResult.isEmpty()) {
            heroCopy.add(heroText("저장된 시작 테스트 결과가 없어요. 원할 때 시작 테스트를 해 보세요.", 16, false));
        }
        hero.add(heroCopy, BorderLayout.CENTER);
        profile.ifPresent(value -> {
            AvatarBadge avatar = new AvatarBadge(value.avatar());
            avatar.setPreferredSize(new Dimension(130, 165));
            JPanel mascot = panel(new BorderLayout(0, 8));
            mascot.add(avatar, BorderLayout.CENTER);
            customize.setFont(GameFonts.at(13));
            customize.setMargin(new java.awt.Insets(8, 6, 8, 6));
            customize.setEnabled(false);
            mascot.add(customize, BorderLayout.SOUTH);
            hero.add(mascot, BorderLayout.WEST);
        });
        radar = new RadarChart(assessmentResult, false);
        radar.setPreferredSize(new Dimension(370, 210));
        hero.add(radar, BorderLayout.EAST);
        body.add(hero, BorderLayout.NORTH);

        JPanel heading = panel(new GridLayout(2, 1, 0, 6));
        heading.setPreferredSize(new Dimension(700, 62));
        heading.add(sectionTitle);
        heading.add(sectionDescription);
        learning.add(heading, BorderLayout.NORTH);
        List<String> recommendedIds = assessmentResult.stream().flatMap(result -> result.recommendedAreas().stream())
                .map(brainclassroom.model.StarterAssessmentRecord.Area::areaId).toList();
        for (LearningArea area : LearningArea.catalog()) {
            GameTheme theme = GameTheme.forArea(area.id());
            JButton card = new ClickFeedback.Button();
            card.setName("area-" + area.id());
            card.setLayout(new BorderLayout(8, 10));
            card.setBackground(theme.background());
            card.setFocusPainted(true);
            card.setHorizontalAlignment(JButton.LEFT);
            boolean recommended = recommendedIds.contains(area.id());
            card.getAccessibleContext().setAccessibleName(area.title() + (recommended ? " 추천 학습" : "") + " 선택");
            JLabel icon = label(area.symbol(), 24, true);
            icon.setForeground(theme.accentDark());
            card.add(icon, BorderLayout.WEST);
            JPanel words = new JPanel();
            words.setLayout(new BoxLayout(words, BoxLayout.Y_AXIS));
            words.setOpaque(false);
            WrappingLabel title = new WrappingLabel(area.title(), 19, true);
            WrappingLabel subtitle = new WrappingLabel(
                    (recommended ? "추천 학습 · " : "") + area.subtitle(), 12, recommended);
            cardLabels.add(title);
            cardLabels.add(subtitle);
            words.add(title);
            words.add(Box.createVerticalStrut(5));
            words.add(subtitle);
            card.add(words, BorderLayout.CENTER);
            card.addActionListener(event -> {
                selectedArea = area;
                updateSelection();
                if (areaHandler != null) areaHandler.accept(area);
            });
            card.setBorder(BorderFactory.createEmptyBorder(17, 17, 17, 17));
            card.getModel().addChangeListener(event -> {
                if (card.getModel().isRollover() && !selectedArea.id().equals(area.id())) {
                    selectedArea = area;
                    updateSelection();
                }
            });
            card.addFocusListener(new java.awt.event.FocusAdapter() {
                @Override public void focusGained(java.awt.event.FocusEvent event) {
                    selectedArea = area;
                    updateSelection();
                }
            });
            grid.add(card);
        }
        learning.add(grid, BorderLayout.CENTER);
        body.add(learning, BorderLayout.CENTER);

        detailPanel.setLayout(new BoxLayout(detailPanel, BoxLayout.Y_AXIS));
        detailPanel.setBackground(Color.WHITE);
        detailPanel.setBorder(BorderFactory.createEmptyBorder(22, 22, 22, 22));
        learning.add(detailPanel, BorderLayout.EAST);
        return body;
    }


    void setAreaHandler(Consumer<LearningArea> handler) {
        areaHandler = handler;
    }

    void setCustomizeHandler(Runnable handler) {
        customizeAction = handler;
        customize.setEnabled(true);
    }

    private void updateSelection() {
        detailPanel.removeAll();
        detailLabels.clear();
        addDetail(label("오늘의 학습", 15, true), 10);
        JLabel heading = label(selectedArea.title(), 23, true);
        heading.setName("area-preview-title");
        addDetail(heading, 10);
        AvatarBadge mascot = new AvatarBadge(profile.map(StudentProfile::avatar)
                .orElse(brainclassroom.model.MascotStyle.DEFAULT.encode()));
        mascot.setName("area-mascot");
        mascot.setActivity(selectedArea.id());
        mascot.setPreferredSize(new Dimension(240, 245));
        mascot.setMaximumSize(new Dimension(Integer.MAX_VALUE, 245));
        addDetail(mascot, 10);
        WrappingLabel description = new WrappingLabel(selectedArea.abilityDescription(), 16, false);
        description.setName("area-ability-description");
        detailLabels.add(description);
        addDetail(description, 16);
        WrappingLabel hint = new WrappingLabel("분야를 누르면 게임과 최고 기록을 볼 수 있어요.", 13, false);
        detailLabels.add(hint);
        addDetail(hint, 0);
        contentWidth = -1;
        revalidate();
        detailPanel.revalidate();
        detailPanel.repaint();
    }

    private WrappingLabel heroText(String text, int size, boolean bold) {
        WrappingLabel label = new WrappingLabel(text, size, bold);
        label.setAlignmentX(LEFT_ALIGNMENT);
        heroLabels.add(label);
        return label;
    }

    @Override
    public void doLayout() {
        int width = Math.max(280, getWidth() - 52);
        if (body != null && width != contentWidth) {
            contentWidth = width;
            boolean wide = width >= 1000;
            boolean compact = width < 720;
            header.remove(navigation);
            header.add(navigation, compact ? BorderLayout.SOUTH : BorderLayout.EAST);
            hero.remove(radar);
            hero.add(radar, wide ? BorderLayout.EAST : BorderLayout.SOUTH);
            int copyWidth = width - 52 - (profile.isPresent() ? 154 : 0) - (wide ? 390 : 0);
            heroLabels.forEach(label -> label.fitWidth(copyWidth));
            int heroHeight = Math.max(210, heroCopy.getPreferredSize().height) + 48 + (wide ? 0 : 222);
            hero.setPreferredSize(new Dimension(width, heroHeight));
            learning.remove(detailPanel);
            learning.add(detailPanel, wide ? BorderLayout.EAST : BorderLayout.SOUTH);
            int detailWidth = wide ? 300 : width;
            detailLabels.forEach(label -> label.fitWidth(detailWidth - 44));
            detailPanel.setPreferredSize(null);
            int detailHeight = detailPanel.getPreferredSize().height;
            detailPanel.setPreferredSize(new Dimension(detailWidth, detailHeight));
            int columns = compact ? 1 : 2;
            grid.setLayout(new GridLayout(0, columns, 14, 14));
            int cardWidth = ((wide ? width - 320 : width) - (columns - 1) * 14) / columns;
            cardLabels.forEach(label -> label.fitWidth(cardWidth - 96));
            grid.setPreferredSize(new Dimension(width, (6 / columns) * 130 + (6 / columns - 1) * 14));
            int learningHeight = 78 + grid.getPreferredSize().height;
            learning.setPreferredSize(new Dimension(width, wide
                    ? Math.max(learningHeight, detailHeight) : learningHeight + 16 + detailHeight));
            body.setPreferredSize(new Dimension(width, heroHeight + 24 + learning.getPreferredSize().height));
        }
        super.doLayout();
    }

    private static final class ScrollBody extends JPanel implements Scrollable {
        ScrollBody() {
            super(new BorderLayout(24, 24));
            setOpaque(false);
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle rect, int orientation, int direction) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle rect, int orientation, int direction) { return Math.max(24, rect.height - 24); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    private void addDetail(javax.swing.JComponent component, int bottomGap) {
        component.setAlignmentX(LEFT_ALIGNMENT);
        detailPanel.add(component);
        detailPanel.add(Box.createVerticalStrut(bottomGap));
    }
}
