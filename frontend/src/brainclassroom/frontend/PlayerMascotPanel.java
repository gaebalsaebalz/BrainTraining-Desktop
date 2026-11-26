package brainclassroom.frontend;

import brainclassroom.onboarding.StudentProfile;
import java.awt.BorderLayout;
import java.awt.Dimension;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** 게임판 왼쪽 아래에 표시하는 현재 학원생의 이름·나이와 저장된 마스코트. */
@SuppressWarnings("serial")
final class PlayerMascotPanel extends JPanel {
    private final AvatarBadge mascot;
    private final ThoughtCloud cloud = new ThoughtCloud();
    PlayerMascotPanel(StudentProfile profile) {
        this(profile, false);
    }

    PlayerMascotPanel(StudentProfile profile, boolean inGame) {
        super(new BorderLayout(0, 6));
        setName("game-player"); setOpaque(false);
        setPreferredSize(new Dimension(140, inGame ? 305 : 190));
        JLabel name = Ui.nameLabel(profile.name(), 17, 132);
        name.setHorizontalAlignment(JLabel.CENTER); name.setName("game-player-name");
        JPanel identity = Ui.panel(new BorderLayout(0, 4));
        identity.add(name, BorderLayout.NORTH);
        if (inGame) {
            JLabel age = Ui.label(profile.age() + "세", 20, true);
            age.setHorizontalAlignment(JLabel.CENTER); age.setName("game-player-age");
            identity.add(age, BorderLayout.SOUTH);
        }
        add(identity, BorderLayout.NORTH);
        mascot = new AvatarBadge(profile.avatar());
        mascot.setName("game-player-mascot");
        JPanel character = Ui.panel(new BorderLayout());
        if (inGame) character.add(cloud, BorderLayout.NORTH);
        character.add(mascot, BorderLayout.CENTER);
        add(character, BorderLayout.CENTER);
        addPropertyChangeListener(brainclassroom.game.AnswerReaction.PROPERTY,
                event -> setReaction((brainclassroom.game.AnswerReaction) event.getNewValue()));
    }

    void setReaction(brainclassroom.game.AnswerReaction reaction) {
        mascot.setReaction(reaction);
        cloud.setThinking(reaction == null);
        revalidate(); repaint();
    }

    static StudentProfile example() {
        return new StudentProfile("preview", "연습친구", 9, "선택 안 함", brainclassroom.model.MascotStyle.DEFAULT.encode());
    }
}
