package brainclassroom.frontend;

import brainclassroom.game.GameFonts;
import java.awt.Color;
import java.awt.Dimension;
import java.util.function.Supplier;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/** 독립 실행 예시 패널에서 사용하는 색상과 미리보기 창. 기본 컴포넌트는 Ui를 사용한다. */
final class FrontendUi {
    static { GameFonts.install(); }

    static final Color DARK_BG = new Color(0x111E31);
    static final Color DARK_BOARD = new Color(0x192A40);
    static final Color DARK_LINE = new Color(0x34465D);
    static final Color DARK_MUTED = new Color(0xB5C2D1);
    static final Color DARK_MINT = new Color(0x88E1D2);
    static final Color DARK_GOLD = new Color(0xFFD276);
    static final Color DARK_CORAL = new Color(0xFF897F);

    private FrontendUi() {
    }

    static void showPreview(String title, Supplier<JPanel> factory, int width, int height, Dimension minimum) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame(title);
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.setContentPane(factory.get());
            frame.pack();
            frame.setMinimumSize(minimum != null ? minimum : frame.getSize());
            frame.setSize(Math.max(width, frame.getWidth()), Math.max(height, frame.getHeight()));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}

