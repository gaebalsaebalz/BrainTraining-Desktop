package brainclassroom.frontend;

import brainclassroom.game.GameFonts;

import brainclassroom.game.ClickFeedback;

import java.awt.Color;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** 화면에서 공통으로 사용하는 패널·라벨·버튼과 HTML 글꼴 처리. */
final class Ui {
    static { GameFonts.install(); }
    static final Color BACKGROUND = new Color(247, 248, 244);
    static final Color GREEN = new Color(41, 103, 78);
    static final Color INK = new Color(38, 54, 48);

    private Ui() {
    }

    static JLabel label(String text, int size, boolean bold) {
        return label(text, size, INK);
    }

    static JLabel label(String text, int size, Color color) {
        JLabel label = new JLabel(html(text));
        label.setFont(GameFonts.at(size));
        label.setForeground(color);
        return label;
    }

    static JLabel paragraph(String text, int width) {
        return label("<html><div style='width:" + width + "px'>" + escape(text) + "</div></html>", 16, false);
    }

    static JLabel nameLabel(String name, int size, int width) {
        WrappingLabel label = new WrappingLabel(name, size, true);
        var metrics = label.getFontMetrics(label.getFont());
        StringBuilder lines = new StringBuilder();
        String line = "";
        for (String word : name.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && metrics.stringWidth(candidate) > width - 2) {
                lines.append(escape(line)).append("<br>");
                line = word;
            } else {
                line = candidate;
            }
        }
        lines.append(escape(line));
        label.setText("<html><div style='text-align:center'>" + lines + "</div></html>");
        label.setHorizontalAlignment(JLabel.CENTER);
        label.setVerticalAlignment(JLabel.CENTER);
        label.getAccessibleContext().setAccessibleName(name);
        label.fitWidth(width);
        return label;
    }

    static String honorificName(String name) {
        return name.endsWith("님") ? name : name + "님";
    }

    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** 지역화된 한글 폰트 이름이 HTML에서 기본 글꼴로 대체되지 않도록 지정한다. */
    static String html(String text) {
        if (text == null || !text.startsWith("<html>")) return text;
        String body = "<body style=\"font-family:'" + GameFonts.family() + "'\">";
        if (text.startsWith("<html>" + body)) return text;
        String content = text.substring(6, text.endsWith("</html>") ? text.length() - 7 : text.length());
        return "<html>" + body + content + "</body></html>";
    }

    static JPanel panel(java.awt.LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    static JButton button(String name, String text, Runnable action) {
        JButton button = new ClickFeedback.Button(text);
        button.setName(name);
        button.setFont(GameFonts.at(17));
        button.setMargin(new java.awt.Insets(12, 24, 12, 24));
        button.addActionListener(event -> action.run());
        return button;
    }

    static void padding(JPanel panel, int amount) {
        panel.setBorder(BorderFactory.createEmptyBorder(amount, amount, amount, amount));
    }
}
