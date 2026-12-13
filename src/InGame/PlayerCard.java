package InGame;

import javax.swing.*;
import javax.swing.border.LineBorder;
import java.awt.*;

// 경기 화면 왼쪽에 플레이어 번호, 닉네임, 현재 역할을 표시하는 패널이다.
public class PlayerCard extends JPanel {
    // 공격·수비가 바뀔 때 수정할 역할 표시 라벨이다.
    private final JLabel roleLabel;

    // 플레이어 정보와 테두리 색상 설정을 받아 세 줄짜리 정보 카드를 생성한다.
    public PlayerCard(String playerTitle, String name, String role, boolean isBlueBorder) {
        super(new GridLayout(3, 1, 0, 5));
        setMaximumSize(new Dimension(220, 145));
        setPreferredSize(new Dimension(220, 145));
        setBackground(new Color(18, 20, 24));
        setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(isBlueBorder ? new Color(75, 145, 220) : new Color(75, 80, 90), 2, true),
                BorderFactory.createEmptyBorder(15, 10, 15, 10)
        ));

        // 첫 줄에는 플레이어 번호를 표시한다.
        JLabel titleLabel = new JLabel(playerTitle, SwingConstants.CENTER);
        titleLabel.setFont(new Font("Dialog", Font.BOLD, 17));
        titleLabel.setForeground(new Color(220, 225, 235));

        // 두 번째 줄에는 실제 닉네임을 표시한다.
        JLabel nameLabel = new JLabel(name, SwingConstants.CENTER);
        nameLabel.setFont(new Font("맑은 고딕", Font.BOLD, 17));
        nameLabel.setForeground(Color.WHITE);

        // 세 번째 줄에는 현재 공격자 또는 수비자 역할을 표시한다.
        roleLabel = new JLabel(role, SwingConstants.CENTER);
        roleLabel.setFont(new Font("맑은 고딕", Font.BOLD, 16));
        roleLabel.setForeground(new Color(180, 190, 205));

        add(titleLabel);
        add(nameLabel);
        add(roleLabel);
    }

    // 라운드가 바뀌면 카드 전체를 다시 만들지 않고 역할 문구만 변경한다.
    public void setRole(String role) {
        roleLabel.setText(role);
    }
}