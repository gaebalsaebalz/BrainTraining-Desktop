package brainclassroom.game;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** 학습·테스트 게임 왼쪽 위에서 함께 사용하는 분야 표시. */
@SuppressWarnings("serial")
public final class GameAreaBadge extends JPanel {
    private final Color fill;

    public GameAreaBadge(String areaId) {
        super(new GridLayout(3, 1, 0, 8));
        GameTheme theme = GameTheme.forArea(areaId);
        fill = theme.accentDark();
        setName("game-area-badge");
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(22, 8, 22, 8));
        setPreferredSize(new Dimension(108, 158));
        String title = switch (areaId) {
            case "math" -> "수학능력"; case "logic" -> "논리추론"; case "spatial" -> "공간지각";
            case "memory" -> "기억력"; case "attention" -> "주의집중"; case "flexibility" -> "사고전환";
            default -> throw new IllegalArgumentException("알 수 없는 분야입니다.");
        };
        getAccessibleContext().setAccessibleName(title + " 학습하기");
        for (String text : new String[] {theme.symbol(), title, "학습하기"}) {
            JLabel label = new JLabel(text, JLabel.CENTER);
            label.setFont(GameFonts.at(text.equals(theme.symbol()) ? 30 : 16));
            label.setForeground(Color.WHITE);
            add(label);
        }
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(fill);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 42, 42);
        } finally { g.dispose(); }
        super.paintComponent(graphics);
    }
}
