package InGame;

import javax.swing.*;
import javax.swing.border.LineBorder;
import java.awt.*;

public class PlayerCard extends JPanel {
    private final JLabel roleLabel;

    public PlayerCard(String playerTitle, String name, String role, boolean isBlueBorder) {
        super(new GridLayout(3, 1, 0, 5));
        setMaximumSize(new Dimension(220, 145));
        setPreferredSize(new Dimension(220, 145));
        setBackground(new Color(18, 20, 24));
        setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(isBlueBorder ? new Color(75, 145, 220) : new Color(75, 80, 90), 2, true),
                BorderFactory.createEmptyBorder(15, 10, 15, 10)
        ));

        JLabel titleLabel = new JLabel(playerTitle, SwingConstants.CENTER);
        titleLabel.setFont(new Font("Dialog", Font.BOLD, 17));
        titleLabel.setForeground(new Color(220, 225, 235));

        JLabel nameLabel = new JLabel(name, SwingConstants.CENTER);
        nameLabel.setFont(new Font("맑은 고딕", Font.BOLD, 17));
        nameLabel.setForeground(Color.WHITE);

        roleLabel = new JLabel(role, SwingConstants.CENTER);
        roleLabel.setFont(new Font("맑은 고딕", Font.BOLD, 16));
        roleLabel.setForeground(new Color(180, 190, 205));

        add(titleLabel);
        add(nameLabel);
        add(roleLabel);
    }

    public void setRole(String role) {
        roleLabel.setText(role);
    }
}