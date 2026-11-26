package brainclassroom.frontend;

import java.awt.Graphics;
import javax.swing.JPanel;

/** 테스트·학습 공통 바탕색과 도형 무늬. */
@SuppressWarnings("serial")
final class AssessmentBackdropPanel extends JPanel {
    private final AssessmentTheme theme;

    AssessmentBackdropPanel(AssessmentTheme theme) {
        this.theme = theme;
        setOpaque(false);
    }

    @Override protected void paintComponent(Graphics graphics) {
        theme.shared().paintBackdrop(graphics, getWidth(), getHeight());
        super.paintComponent(graphics);
    }
}
