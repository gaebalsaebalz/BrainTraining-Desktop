package brainclassroom.frontend;

import brainclassroom.game.AnswerReaction;
import java.awt.BorderLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import javax.swing.JComponent;
import javax.swing.JPanel;

/** 현재 문제 위에 판정 그림을 겹쳐 보여 준다. 판정·다음 문제 시각은 서비스가 관리한다. */
@SuppressWarnings("serial")
final class AnswerReactionPanel extends JPanel {
    private final AnswerReaction reaction;
    AnswerReactionPanel(JComponent question, AnswerReaction reaction) {
        super(new BorderLayout()); setOpaque(false); this.reaction = reaction;
        setName("answer-reaction");
        getAccessibleContext().setAccessibleName(reaction.description());
        add(question, BorderLayout.CENTER);
    }
    @Override protected void paintChildren(Graphics graphics) {
        super.paintChildren(graphics);
        reaction.paint((Graphics2D) graphics, new Rectangle(0, 0, getWidth(), getHeight()));
    }
}
