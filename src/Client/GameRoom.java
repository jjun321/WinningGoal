package Client;

import Protocol.Protocol;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Consumer;

public class GameRoom extends JFrame {
    private String roomId;
    private String roomTitle;
    private String userName;
    private Consumer<String> networkSender;
    private Runnable onExitCallback;

    // GameFieldRoom은 오직 GameRoom 내부에서만 생성 및 관리
    private GameFieldRoom gameFieldRoom = null;

    // UI 컴포넌트
    private JPanel p1Card, p2Card;
    private JLabel p1NameLabel, p1OrderLabel, p1StatusLabel;
    private JLabel p2NameLabel, p2OrderLabel, p2StatusLabel;

    private JButton firstOrderBtn, secondOrderBtn;
    private JButton readyBtn, exitBtn;

    private String selectedOrder = "선공";
    private boolean isReady = false;

    public GameRoom(String roomId, String roomTitle, String userName,
                    Consumer<String> networkSender, Runnable onExitCallback) {
        this.roomId = roomId;
        this.roomTitle = roomTitle;
        this.userName = userName;
        this.networkSender = networkSender;
        this.onExitCallback = onExitCallback;

        setTitle("게임 대기실 - " + userName);
        setSize(920, 660);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);

        initUI();
        setVisible(true);
        SoundManager.play("Field.wav");
    }

    private void initUI() {
        JPanel outerBg = new JPanel(new BorderLayout());
        outerBg.setBackground(Color.WHITE);
        outerBg.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        // 둥근 외곽 프레임 컨테이너
        JPanel frameContainer = new RoundedPanel(30, new Color(242, 247, 253), new Color(150, 170, 195), 2);
        frameContainer.setLayout(new BorderLayout());

        // 중앙 메인 컨텐츠 영역
        JPanel centerPanel = new JPanel();
        centerPanel.setOpaque(false);
        centerPanel.setLayout(new BoxLayout(centerPanel, BoxLayout.Y_AXIS));
        centerPanel.setBorder(BorderFactory.createEmptyBorder(25, 60, 30, 60));

        // 방 제목
        JLabel titleLabel = new JLabel(roomTitle);
        titleLabel.setFont(new Font("맑은 고딕", Font.BOLD, 28));
        titleLabel.setForeground(new Color(20, 52, 92));
        titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        centerPanel.add(titleLabel);
        centerPanel.add(Box.createVerticalStrut(25));

        // PLAYER 1 vs PLAYER 2 카드 영역
        JPanel vsContainer = new JPanel(new GridBagLayout());
        vsContainer.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();

        p1NameLabel = new JLabel(userName, SwingConstants.CENTER);
        p1OrderLabel = new JLabel("[선공]", SwingConstants.CENTER);
        p1StatusLabel = new JLabel("대기 중", SwingConstants.CENTER);
        p1Card = createPlayerCard("PLAYER 1", p1NameLabel, p1OrderLabel, p1StatusLabel, true);

        JLabel vsLabel = new JLabel("VS", SwingConstants.CENTER);
        vsLabel.setFont(new Font("Dialog", Font.BOLD, 28));
        vsLabel.setForeground(new Color(85, 100, 120));
        vsLabel.setBorder(BorderFactory.createEmptyBorder(0, 35, 0, 35));

        p2NameLabel = new JLabel("상대 대기 중...", SwingConstants.CENTER);
        p2OrderLabel = new JLabel("[후공]", SwingConstants.CENTER);
        p2StatusLabel = new JLabel("대기 중", SwingConstants.CENTER);
        p2Card = createPlayerCard("PLAYER 2", p2NameLabel, p2OrderLabel, p2StatusLabel, false);

        gbc.gridx = 0; vsContainer.add(p1Card, gbc);
        gbc.gridx = 1; vsContainer.add(vsLabel, gbc);
        gbc.gridx = 2; vsContainer.add(p2Card, gbc);
        centerPanel.add(vsContainer);
        centerPanel.add(Box.createVerticalStrut(30));

        // "공격 순서를 선택하세요!" 안내 바
        JPanel guideBox = new RoundedPanel(12, Color.WHITE, new Color(175, 190, 205), 1);
        guideBox.setLayout(new GridBagLayout());
        guideBox.setMaximumSize(new Dimension(560, 40));
        guideBox.setPreferredSize(new Dimension(560, 40));
        guideBox.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel orderGuideLabel = new JLabel("공격 순서를 선택하세요!");
        orderGuideLabel.setFont(new Font("맑은 고딕", Font.BOLD, 16));
        orderGuideLabel.setForeground(new Color(30, 40, 55));
        guideBox.add(orderGuideLabel);

        centerPanel.add(guideBox);
        centerPanel.add(Box.createVerticalStrut(14));

        // 선공 / 후공 선택 버튼 패널
        JPanel orderBtnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 28, 0));
        orderBtnPanel.setOpaque(false);

        firstOrderBtn = new JButton("선공");
        secondOrderBtn = new JButton("후공");
        styleOrderButton(firstOrderBtn, true);
        styleOrderButton(secondOrderBtn, false);

        firstOrderBtn.addActionListener(e -> selectOrder("선공"));
        secondOrderBtn.addActionListener(e -> selectOrder("후공"));

        orderBtnPanel.add(firstOrderBtn);
        orderBtnPanel.add(secondOrderBtn);
        centerPanel.add(orderBtnPanel);
        centerPanel.add(Box.createVerticalStrut(30));

        // 하단 준비하기 / 나가기 버튼 패널
        JPanel bottomBtnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 30, 0));
        bottomBtnPanel.setOpaque(false);

        readyBtn = new JButton("준비하기");
        readyBtn.setPreferredSize(new Dimension(230, 56));
        readyBtn.setFont(new Font("맑은 고딕", Font.BOLD, 20));
        readyBtn.setBackground(new Color(35, 115, 195));
        readyBtn.setForeground(Color.WHITE);
        readyBtn.setFocusPainted(false);

        exitBtn = new JButton("나가기");
        exitBtn.setPreferredSize(new Dimension(180, 56));
        exitBtn.setFont(new Font("맑은 고딕", Font.BOLD, 20));
        exitBtn.setBackground(new Color(228, 236, 245));
        exitBtn.setForeground(new Color(35, 50, 70));
        exitBtn.setFocusPainted(false);

        readyBtn.addActionListener(e -> toggleReady());
        exitBtn.addActionListener(e -> {
            networkSender.accept(Protocol.LEAVE);
            onExitCallback.run();
        });

        bottomBtnPanel.add(readyBtn);
        bottomBtnPanel.add(exitBtn);
        centerPanel.add(bottomBtnPanel);

        frameContainer.add(centerPanel, BorderLayout.CENTER);
        outerBg.add(frameContainer, BorderLayout.CENTER);
        add(outerBg);
    }

    private JPanel createPlayerCard(String roleTitle, JLabel nameLbl, JLabel orderLbl, JLabel statusLbl, boolean isBlueBorder) {
        Color borderColor = isBlueBorder ? new Color(35, 115, 195) : new Color(185, 195, 205);
        RoundedPanel card = new RoundedPanel(35, Color.WHITE, borderColor, 2);
        card.setLayout(new GridLayout(4, 1, 0, 2));
        card.setPreferredSize(new Dimension(270, 180));
        card.setBorder(BorderFactory.createEmptyBorder(16, 15, 16, 15));

        JLabel titleLbl = new JLabel(roleTitle, SwingConstants.CENTER);
        titleLbl.setFont(new Font("Dialog", Font.BOLD, 19));
        titleLbl.setForeground(new Color(30, 40, 55));

        nameLbl.setFont(new Font("맑은 고딕", Font.BOLD, 18));
        nameLbl.setForeground(new Color(30, 40, 55));

        orderLbl.setFont(new Font("맑은 고딕", Font.BOLD, 17));
        orderLbl.setForeground(new Color(30, 40, 55));

        statusLbl.setFont(new Font("맑은 고딕", Font.BOLD, 17));
        statusLbl.setForeground(new Color(50, 65, 85));

        card.add(titleLbl);
        card.add(nameLbl);
        card.add(orderLbl);
        card.add(statusLbl);
        return card;
    }

    private void styleOrderButton(JButton btn, boolean selected) {
        btn.setPreferredSize(new Dimension(115, 38));
        btn.setFont(new Font("맑은 고딕", Font.BOLD, 16));
        btn.setFocusPainted(false);
        if (selected) {
            btn.setBackground(new Color(35, 115, 195));
            btn.setForeground(Color.WHITE);
        } else {
            btn.setBackground(new Color(228, 236, 245));
            btn.setForeground(new Color(35, 50, 70));
        }
    }

    private void selectOrder(String order) {
        if (isReady) return;
        this.selectedOrder = order;
        styleOrderButton(firstOrderBtn, order.equals("선공"));
        styleOrderButton(secondOrderBtn, order.equals("후공"));
        networkSender.accept("SELECT_ORDER " + order);
    }

    private void toggleReady() {
        isReady = !isReady;
        readyBtn.setText(isReady ? "준비 취소" : "준비하기");
        readyBtn.setBackground(isReady ? new Color(115, 130, 145) : new Color(35, 115, 195));
        firstOrderBtn.setEnabled(!isReady);
        secondOrderBtn.setEnabled(!isReady);

        networkSender.accept("READY " + isReady + "|" + selectedOrder);
    }

    // GameRoom -> GameFieldRoom 전환
    private void openGameFieldRoom(String p1Name, String p2Name, String firstAttacker) {
        // 기존 게임 방 대기실을 숨기고 경기 창을 열어 종료 후 다시 사용할 수 있게 한다.
        setVisible(false);
        gameFieldRoom = new GameFieldRoom(
                roomId,
                userName,
                p1Name,
                p2Name,
                firstAttacker,
                networkSender,
                this::returnFromGameField
        );
    }

    // GameFieldRoom -> GameRoom 복귀
    private void returnFromGameField() {
        if (gameFieldRoom != null) {
            gameFieldRoom.dispose();
            gameFieldRoom = null;
        }
        // 경기 종료 후 로컬 준비 상태와 버튼을 초기화한다. 서버 상태 초기화는 서버에서 별도로 처리해야 한다.
        isReady = false;
        readyBtn.setText("준비하기");
        readyBtn.setBackground(new Color(35, 115, 195));
        firstOrderBtn.setEnabled(true);
        secondOrderBtn.setEnabled(true);
        setVisible(true);
        SoundManager.play("Field.wav");
    }

    // 서버 메시지 수신 및 분기 처리
    public void handleServerMessage(String msg) {
        String[] parts = msg.split("\\|");
        String cmd = parts[0];

        if (cmd.equals(Protocol.ORDER_CHANGE_BLOCKED)) {
            JOptionPane.showMessageDialog(this,
                    "역할을 바꿀 수 없습니다! 준비를 취소해야합니다", "순서 변경 불가", JOptionPane.WARNING_MESSAGE);
        } else if (cmd.equals("ROOM_STATE") && parts.length >= 7) {
            String p1Name = parts[1];
            String p1Order = parts[2];
            boolean p1Ready = Boolean.parseBoolean(parts[3]);

            String p2Name = parts[4];
            String p2Order = parts[5];
            boolean p2Ready = Boolean.parseBoolean(parts[6]);

            p1NameLabel.setText(p1Name);
            p1OrderLabel.setText("[" + p1Order + "]");
            p1StatusLabel.setText(p1Ready ? "준비 완료" : "대기 중");
            ((RoundedPanel) p1Card).setBorderColor(p1Ready ? new Color(35, 115, 195) : new Color(185, 195, 205));

            p2NameLabel.setText(p2Name);
            p2OrderLabel.setText("[" + p2Order + "]");
            p2StatusLabel.setText(p2Ready ? "준비 완료" : "대기 중");
            ((RoundedPanel) p2Card).setBorderColor(p2Ready ? new Color(35, 115, 195) : new Color(185, 195, 205));

            // 서버가 확정한 양쪽 순서를 각 플레이어 화면의 버튼 선택 상태로 반영
            boolean isPlayer1 = userName.equals(p1Name);
            boolean isPlayer2 = userName.equals(p2Name);
            isReady =  isPlayer1 ? p1Ready : isPlayer2 && p2Ready;
            readyBtn.setText(isReady ? "준비 취소" : "준비하기");
            readyBtn.setBackground(isReady ? new Color(115, 130, 145) : new Color(35, 115, 195));

            // 상대의 선택에 따른 자동 순서 변경은 준비 상태와 관계없이 화면에 반영
            firstOrderBtn.setEnabled(true);
            secondOrderBtn.setEnabled(true);

            if (userName.equals(p1Name)) {
                this.selectedOrder = p1Order;
                styleOrderButton(firstOrderBtn, p1Order.equals("선공"));
                styleOrderButton(secondOrderBtn, p1Order.equals("후공"));
            } else if (userName.equals(p2Name)) {
                this.selectedOrder = p2Order;
                styleOrderButton(firstOrderBtn, p2Order.equals("선공"));
                styleOrderButton(secondOrderBtn, p2Order.equals("후공"));
            }
        // 서버가 경기 시작을 알리면 두 플레이어와 첫 공격자 정보를 경기 화면에 전달한다.
        } else if (cmd.equals("GAME_START") && parts.length >= 5) {
            openGameFieldRoom(parts[2], parts[3], parts[4]);
        // 경기 창이 열려 있으면 라운드 및 결과 메시지를 해당 창으로 전달한다.
        } else if (gameFieldRoom != null) {
            gameFieldRoom.handleServerMessage(msg);
        }
    }

    @Override
    public void dispose() {
        if (gameFieldRoom != null) {
            gameFieldRoom.dispose();
            gameFieldRoom = null;
        }
        super.dispose();
    }

    // 둥근 모서리 패널 유틸 클래스
    private static class RoundedPanel extends JPanel {
        private int radius;
        private Color bgColor;
        private Color borderColor;
        private int borderWidth;

        public RoundedPanel(int radius, Color bgColor, Color borderColor, int borderWidth) {
            this.radius = radius;
            this.bgColor = bgColor;
            this.borderColor = borderColor;
            this.borderWidth = borderWidth;
            setOpaque(false);
        }

        public void setBorderColor(Color borderColor) {
            this.borderColor = borderColor;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int offset = borderWidth / 2;
            Shape round = new RoundRectangle2D.Float(offset, offset, getWidth() - borderWidth, getHeight() - borderWidth, radius, radius);
            g2.setColor(bgColor);
            g2.fill(round);
            if (borderWidth > 0) {
                g2.setColor(borderColor);
                g2.setStroke(new BasicStroke(borderWidth));
                g2.draw(round);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
