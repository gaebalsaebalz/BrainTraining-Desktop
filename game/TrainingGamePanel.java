package brainclassroom.game;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** 판정·입력은 각 게임에 두고 테스트와 같은 배경·게임판·컨트롤을 제공한다. */
@SuppressWarnings("serial")
public abstract class TrainingGamePanel extends JPanel {
    private final GameTheme theme;
    private final String areaId;
    private JPanel areaBadge;
    private JPanel sidebar;
    private JComponent player;
    private JPanel reactionCard;
    private AnswerReaction answerReaction;
    private java.util.List<JComponent> standaloneControls = java.util.List.of();

    protected TrainingGamePanel(String areaId) {
        GameFonts.install();
        this.areaId = areaId;
        theme = GameTheme.forArea(areaId);
    }

    public final GameTheme theme() { return theme; }

    /** 미리보기에서만 호출한다. 매 반복에 같은 세 문제를 본래 입력 경로로 푼다. */
    public final DemoPlayback createDemoPlayback() {
        demoRandom().setSeed(20261115L);
        startGame(0);
        return new DemoPlayback(this::demoQuestion, this::demoCorrectCount,
                index -> demoTarget(), this::stopGame);
    }

    public abstract void startGame(int initialLevelIndex);
    public abstract void stopGame();
    protected abstract java.util.Random demoRandom();
    protected abstract Object demoQuestion();
    protected abstract int demoCorrectCount();
    protected abstract DemoPlayback.Target demoTarget();

    protected final void applyAssessmentTheme(JPanel header, JComponent activity, JPanel footer,
            JComponent... standaloneControls) {
        this.standaloneControls = java.util.List.of(standaloneControls);
        setFont(GameFonts.at(14));
        removeAll();
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder());
        setOpaque(false);
        setBackground(theme.background());
        putClientProperty("game-theme-area", areaId);
        header.setName("training-theme-header");
        header.setOpaque(true); header.setBackground(GameTheme.HEADER);
        header.setBorder(BorderFactory.createEmptyBorder(12, 28, 12, 28));
        for (Component child : header.getComponents()) if (child instanceof JLabel label) {
            label.setForeground(theme.accentDark());
            if (label.getFont().getSize() < 15) label.setFont(GameFonts.at(15));
        }
        add(header, BorderLayout.NORTH);

        JPanel stage = new JPanel(new BorderLayout(18, 0));
        stage.setOpaque(false);
        stage.setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));
        areaBadge = new GameAreaBadge(areaId);
        areaBadge.setName("training-area-badge");
        sidebar = new JPanel(new BorderLayout()); sidebar.setOpaque(false);
        sidebar.add(areaBadge, BorderLayout.NORTH);
        stage.add(sidebar, BorderLayout.WEST);

        JPanel card = new RoundedSurface(theme.surface(), 48, new BorderLayout(0, 14));
        reactionCard = card;
        card.setName("training-theme-card");
        card.setBorder(BorderFactory.createEmptyBorder(18, 18, 16, 18));
        JPanel playfield = new RoundedSurface(theme.playfield(), 32, new BorderLayout());
        playfield.setName("training-theme-playfield");
        playfield.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        playfield.add(activity, BorderLayout.CENTER);
        card.add(playfield, BorderLayout.CENTER);
        footer.setOpaque(false);
        styleControls(footer);
        card.add(footer, BorderLayout.SOUTH);
        stage.add(card, BorderLayout.CENTER);
        add(stage, BorderLayout.CENTER);
    }

    /** 플레이어 렌더러는 앱에서 주입해 독립 게임 실행과의 의존성을 분리한다. */
    public final void setPlayer(JComponent component) {
        if (player != null) sidebar.remove(player);
        player = java.util.Objects.requireNonNull(component);
        player.putClientProperty(AnswerReaction.PROPERTY, answerReaction);
        sidebar.add(player, BorderLayout.SOUTH);
        // 앱은 카운트다운으로 시작하므로 단독 실행용 시작 설정과 반복 안내를 제외한다.
        for (JComponent control : standaloneControls) {
            Container parent = control.getParent();
            if (parent == null) continue;
            parent.remove(control);
            while (parent != null && parent != reactionCard && parent.getComponentCount() == 0) {
                Container owner = parent.getParent();
                if (owner != null) owner.remove(parent);
                parent = owner;
            }
        }
        setMinimumSize(new Dimension(Math.max(1000, getMinimumSize().width), getMinimumSize().height));
        revalidate(); repaint();
    }

    protected final void showAnswerReaction(boolean correct, int promotedLevel) {
        answerReaction = new AnswerReaction(correct, promotedLevel);
        if (player != null) player.putClientProperty(AnswerReaction.PROPERTY, answerReaction);
        firePropertyChange(AnswerReaction.PROPERTY, null, answerReaction);
        repaint();
    }

    protected final void clearAnswerReaction() {
        AnswerReaction previous = answerReaction;
        answerReaction = null;
        if (player != null) player.putClientProperty(AnswerReaction.PROPERTY, null);
        firePropertyChange(AnswerReaction.PROPERTY, previous, null);
        repaint();
    }

    public final AnswerReaction answerReaction() { return answerReaction; }

    @Override protected void paintChildren(Graphics graphics) {
        super.paintChildren(graphics);
        if (answerReaction != null && reactionCard != null) {
            java.awt.Rectangle bounds = javax.swing.SwingUtilities.convertRectangle(
                    reactionCard.getParent(), reactionCard.getBounds(), this);
            answerReaction.paint((Graphics2D) graphics, bounds);
        }
    }

    private void styleControls(Container parent) {
        for (Component child : parent.getComponents()) {
            if (child instanceof AbstractButton button) {
                button.setBackground(GameTheme.CARD);
                button.setForeground(GameTheme.INK);
                button.setFont(GameFonts.at(15));
                button.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(213, 202, 185), 2, true),
                        BorderFactory.createEmptyBorder(8, 14, 8, 14)));
            } else if (child instanceof JComboBox<?> combo) {
                combo.setBackground(GameTheme.CARD); combo.setForeground(GameTheme.INK);
                combo.setFont(GameFonts.at(15));
            } else if (child instanceof Container container) styleControls(container);
        }
    }

    @Override public void doLayout() {
        if (areaBadge != null) areaBadge.getParent().setVisible(player != null || getWidth() >= 1000);
        super.doLayout();
    }

    @Override protected void paintComponent(Graphics graphics) {
        theme.paintBackdrop(graphics, getWidth(), getHeight());
        super.paintComponent(graphics);
    }

    private static final class RoundedSurface extends JPanel {
        private final Color fill;
        private final int arc;
        RoundedSurface(Color fill, int arc, java.awt.LayoutManager layout) {
            super(layout); this.fill = fill; this.arc = arc; setOpaque(false);
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(fill); g.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc); g.dispose();
            super.paintComponent(graphics);
        }
    }
}
