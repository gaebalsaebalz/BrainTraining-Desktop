package brainclassroom.frontend;

import java.awt.Dimension;
import javax.swing.JLabel;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.View;

/** 주어진 폭에 맞춰 줄바꿈하고 필요한 높이를 레이아웃에 전달한다. */
@SuppressWarnings("serial")
final class WrappingLabel extends JLabel {
    WrappingLabel(String text, int size, boolean bold) {
        super("<html>" + Ui.escape(text) + "</html>");
        setFont(Ui.label("", size, bold).getFont());
        setForeground(Ui.INK);
        setVerticalAlignment(TOP);
    }

    @Override public void setText(String text) { super.setText(Ui.html(text)); }

    void fitWidth(int width) {
        int available = Math.max(40, width);
        View view = (View) getClientProperty(BasicHTML.propertyKey);
        view.setSize(available, 0);
        Dimension size = new Dimension(available, (int) Math.ceil(view.getPreferredSpan(View.Y_AXIS)));
        setPreferredSize(size);
        setMinimumSize(size);
        setMaximumSize(size);
        if (getParent() != null) {
            getParent().invalidate();
        }
    }
}
