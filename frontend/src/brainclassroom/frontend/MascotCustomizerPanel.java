package brainclassroom.frontend;

import brainclassroom.game.GameFonts;

import brainclassroom.game.ClickFeedback;
import brainclassroom.model.MascotStyle;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;

/** 카테고리 아이콘과 2행 그림 카드로 고르는 마스코트 옷장. */
@SuppressWarnings("serial")
final class MascotCustomizerPanel extends JPanel {
    private static final Color PALE_YELLOW = new Color(255, 246, 174);
    private MascotStyle style;
    private String category = "clothes";
    private boolean choicesEnabled = true;
    private final AvatarBadge preview;
    private final List<JToggleButton> tabs = new ArrayList<>();
    private final List<ChoiceCard> choices = new ArrayList<>();
    private final JLabel categoryTitle = Ui.label(" ", 20, true);
    private final JLabel selectedTitle = Ui.label(" ", 19, true);
    private final JLabel description = Ui.label(" ", 15, false);
    private final JPanel grid = new JPanel(null) {
        @Override public void doLayout() {
            int gap = 12;
            int side = Math.max(1, Math.min(136, Math.min((getWidth() - gap * 7) / 8, (getHeight() - gap) / 2)));
            int left = (getWidth() - side * 8 - gap * 7) / 2;
            int top = (getHeight() - side * 2 - gap) / 2;
            for (int i = 0; i < getComponentCount(); i++) {
                getComponent(i).setBounds(left + (i % 8) * (side + gap), top + (i / 8) * (side + gap), side, side);
            }
        }
    };

    MascotCustomizerPanel(String avatar) {
        super(new BorderLayout(0, 12));
        setName("mascot-customizer");
        setBackground(ChalkboardPanel.BOARD);
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(16, 20, 12, 20));
        style = MascotStyle.fromAvatar(avatar);
        preview = new AvatarBadge(avatar);
        preview.setName("mascot-preview");
        preview.setPreferredSize(new Dimension(92, 112));

        JPanel heading = Ui.panel(new BorderLayout(0, 4));
        JPanel categories = Ui.panel(new FlowLayout(FlowLayout.CENTER, 20, 0));
        ButtonGroup tabGroup = new ButtonGroup();
        for (String key : List.of("hair", "clothes", "hat", "glasses")) {
            JToggleButton button = new CategoryButton(key);
            button.setName("mascot-tab-" + key);
            button.getAccessibleContext().setAccessibleName(title(key));
            button.setSelected(category.equals(key));
            button.addActionListener(event -> showCategory(key));
            tabGroup.add(button); tabs.add(button); categories.add(button);
        }
        heading.add(categories, BorderLayout.CENTER);
        categoryTitle.setName("mascot-category-title");
        categoryTitle.setForeground(PALE_YELLOW);
        categoryTitle.setHorizontalAlignment(JLabel.CENTER);
        heading.add(categoryTitle, BorderLayout.SOUTH);
        add(heading, BorderLayout.NORTH);
        grid.setName("mascot-choice-grid");
        grid.setOpaque(false);
        grid.setPreferredSize(new Dimension(960, 250));
        add(grid, BorderLayout.CENTER);

        JPanel footer = Ui.panel(new BorderLayout(16, 0));
        footer.add(preview, BorderLayout.WEST);
        JPanel captions = Ui.panel(new java.awt.GridBagLayout());
        JPanel text = Ui.panel(new java.awt.GridLayout(3, 1, 0, 6));
        selectedTitle.setName("mascot-selected-item");
        selectedTitle.setForeground(Color.WHITE);
        description.setForeground(new Color(225, 247, 224));
        JLabel hint = Ui.label("마음에 드는 그림을 골라 나만의 친구를 꾸며 주세요", 14, false);
        hint.setForeground(new Color(213, 238, 210));
        text.add(selectedTitle); text.add(description); text.add(hint);
        captions.add(text);
        footer.add(captions, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);
        showCategory(category);
    }

    String avatar() { return style.encode(); }

    void setChoicesEnabled(boolean enabled) {
        choicesEnabled = enabled;
        tabs.forEach(tab -> tab.setEnabled(enabled));
        choices.forEach(choice -> choice.setEnabled(enabled && choice.value != null));
    }

    private void showCategory(String key) {
        category = key;
        List<String> values = switch (key) {
            case "clothes" -> MascotStyle.CLOTHES;
            case "hair" -> MascotStyle.HAIR;
            case "hat" -> MascotStyle.HATS;
            case "glasses" -> MascotStyle.GLASSES;
            default -> throw new IllegalArgumentException("알 수 없는 꾸미기 분야입니다.");
        };
        categoryTitle.setText(title(key));
        grid.removeAll(); choices.clear();
        ButtonGroup group = new ButtonGroup();
        for (int index = 0; index < 16; index++) {
            // 사진처럼 왼쪽 네 열부터 채우고 오른쪽은 준비 중 카드로 남긴다.
            int option = (index / 8) * 4 + index % 8;
            String value = index % 8 < 4 && option < values.size() ? values.get(option) : null;
            ChoiceCard card = new ChoiceCard(value);
            if (value != null) {
                card.setName("mascot-" + key + "-" + value);
                card.setSelected(value.equals(selected(key)));
                card.getAccessibleContext().setAccessibleName(title(key) + " · " + MascotStyle.label(key, value));
                AvatarBadge thumbnail = new AvatarBadge(withSelection(key, value).encode());
                thumbnail.setName("mascot-thumbnail-" + key + "-" + value);
                thumbnail.setThumbnailCategory(key);
                card.add(thumbnail, BorderLayout.CENTER);
                card.addActionListener(event -> {
                    style = withSelection(key, value);
                    preview.setAvatar(avatar());
                    updateCaption();
                });
                group.add(card);
            } else {
                card.setName("mascot-unavailable-" + index);
                card.getAccessibleContext().setAccessibleName("준비 중");
            }
            card.setEnabled(choicesEnabled && value != null);
            choices.add(card); grid.add(card);
        }
        updateCaption();
        grid.revalidate(); grid.repaint();
    }

    private void updateCaption() {
        selectedTitle.setText(title(category) + " · " + MascotStyle.label(category, selected(category)));
        description.setText(style.description());
    }

    private MascotStyle withSelection(String key, String value) {
        return new MascotStyle(key.equals("clothes") ? value : style.clothes(), key.equals("hair") ? value : style.hair(),
                key.equals("hat") ? value : style.hat(), key.equals("glasses") ? value : style.glasses());
    }

    private String selected(String key) {
        return switch (key) {
            case "clothes" -> style.clothes(); case "hair" -> style.hair();
            case "hat" -> style.hat(); case "glasses" -> style.glasses();
            default -> throw new IllegalArgumentException("알 수 없는 꾸미기 분야입니다.");
        };
    }

    private static String title(String key) {
        return switch (key) {
            case "clothes" -> "옷"; case "hair" -> "헤어"; case "hat" -> "모자"; case "glasses" -> "안경";
            default -> throw new IllegalArgumentException("알 수 없는 꾸미기 분야입니다.");
        };
    }

    private static final class ChoiceCard extends ClickFeedback.ToggleButton {
        private final String value;
        ChoiceCard(String value) {
            this.value = value;
            setLayout(new BorderLayout());
            setContentAreaFilled(false);
            setBorder(BorderFactory.createEmptyBorder(12, 10, 10, 10));
            setFocusPainted(false);
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(value == null ? new Color(119, 198, 158) : Color.WHITE);
            g.fillRoundRect(3, 3, getWidth() - 6, getHeight() - 6, 24, 24);
            if (value == null) {
                g.setColor(new Color(208, 239, 218));
                g.setFont(GameFonts.at(Math.max(18, getHeight() / 2)));
                var metrics = g.getFontMetrics();
                g.drawString("?", (getWidth() - metrics.stringWidth("?")) / 2,
                        (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent());
            }
            g.dispose();
            super.paintComponent(graphics);
        }
        @Override protected void paintChildren(Graphics graphics) {
            super.paintChildren(graphics);
            // 체크는 선택한 품목의 상태 표시다. 호버·누름 효과는 공통 빨간 모서리만 사용한다.
            if (value != null && isSelected()) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int x = getWidth() - 27, y = 7;
                g.setColor(new Color(32, 159, 120)); g.fillOval(x, y, 22, 22);
                g.setColor(Color.WHITE); g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawOval(x, y, 22, 22);
                g.drawLine(x + 5, y + 11, x + 9, y + 15); g.drawLine(x + 9, y + 15, x + 17, y + 7);
                g.dispose();
            }
        }
    }

    private static final class CategoryButton extends ClickFeedback.ToggleButton {
        private final String key;
        CategoryButton(String key) {
            this.key = key;
            setPreferredSize(new Dimension(64, 64));
            setContentAreaFilled(false);
            setBorder(BorderFactory.createEmptyBorder());
            setFocusPainted(false);
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(PALE_YELLOW); g.fillOval(6, 6, 52, 52);
            g.setColor(new Color(156, 141, 76));
            g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (key) {
                case "clothes" -> {
                    g.fillPolygon(new int[] {23, 15, 20, 25, 25, 39, 39, 44, 49, 41, 36, 28},
                            new int[] {20, 25, 34, 31, 46, 46, 31, 34, 25, 20, 23, 23}, 12);
                }
                case "hair" -> {
                    g.drawOval(18, 17, 29, 31);
                    g.fillPolygon(new int[] {18, 21, 31, 41, 47, 45, 40, 36, 31, 26, 23, 19},
                            new int[] {33, 20, 17, 19, 26, 36, 29, 34, 27, 33, 28, 36}, 12);
                }
                case "hat" -> {
                    g.fillArc(19, 17, 27, 30, 0, 180);
                    g.fillRoundRect(13, 31, 39, 11, 10, 10);
                    g.setColor(PALE_YELLOW); g.drawArc(18, 22, 30, 14, 190, 160);
                }
                case "glasses" -> {
                    g.drawOval(14, 26, 15, 15); g.drawOval(36, 26, 15, 15);
                    g.drawArc(29, 29, 7, 8, 0, 180); g.drawLine(10, 24, 15, 29); g.drawLine(49, 29, 54, 24);
                }
                default -> { }
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }
}
