package Client;

import javax.swing.*;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.util.function.Consumer;

public class GameFieldRoom extends JFrame {
    private String roomId;
    private String userName;
    private String p1Name, p2Name;
    private Consumer<String> networkSender;
    private Runnable onGameEndCallback;

    // 상단 배너
    private JLabel topBannerLabel;
    private JLabel roundScoreLabel;

    // 좌측 플레이어 카드
    private JPanel p1Card, p2Card;
    private JLabel p1RoleLabel, p2RoleLabel;

    // 중앙 경기장 UI
    private JPanel fieldPanel;

    // 우측 채팅 UI
    private JTextArea chatArea;
    private JTextField chatInput;
    private JButton chatSendBtn;

    public GameFieldRoom(String roomId, String userName, String p1Name, String p2Name,
                         String firstAttacker, Consumer<String> networkSender, Runnable onGameEndCallback) {
        this.roomId = roomId;
        this.userName = userName;
        this.p1Name = p1Name;
        this.p2Name = p2Name;
        this.networkSender = networkSender;
        this.onGameEndCallback = onGameEndCallback;

        setTitle("승부차기 경기장 - " + userName);
        setSize(1200, 700);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);

        buildGUI();
        appendChat("[시스템] 경기가 시작되었습니다!!");
        setVisible(true);
    }

    private void buildGUI() {
        JPanel rootPanel = new JPanel(new BorderLayout(15, 15));
        rootPanel.setBackground(new Color(24, 27, 32)); // 다크 테마 배경
        rootPanel.setBorder(BorderFactory.createEmptyBorder(15, 20, 20, 20));

        // 경기 상태나타내는 헤더 바
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(new Color(165, 195, 232));
        topBar.setPreferredSize(new Dimension(1160, 50));

        topBannerLabel = new JLabel("제한시간:   ", SwingConstants.RIGHT);
        topBannerLabel.setFont(new Font("맑은 고딕", Font.BOLD, 20));
        topBannerLabel.setForeground(new Color(20, 25, 35));
        topBar.add(topBannerLabel, BorderLayout.EAST);

        // 상단 라운드 및 스코어
        roundScoreLabel = new JLabel("ROUND 1 / 5   SCORE 0 : 0", SwingConstants.CENTER);
        roundScoreLabel.setFont(new Font("Dialog", Font.BOLD, 22));
        roundScoreLabel.setForeground(new Color(20, 25, 20));
        topBar.add(roundScoreLabel, BorderLayout.CENTER);
        rootPanel.add(topBar, BorderLayout.NORTH);

        // 좌측 플레이어 정보 패널 (닉네임/현재 역할)
        JPanel leftPanel = new JPanel();
        leftPanel.setOpaque(false);
        leftPanel.setLayout(new BoxLayout(leftPanel, BoxLayout.Y_AXIS));
        leftPanel.setPreferredSize(new Dimension(230, 580));

        p1RoleLabel = new JLabel("[키커]", SwingConstants.CENTER);
        p1Card = createFieldPlayerCard("PLAYER 1", p1Name, p1RoleLabel, true);

        JLabel vsLabel = new JLabel("VS", SwingConstants.CENTER);
        vsLabel.setFont(new Font("Dialog", Font.BOLD, 26));
        vsLabel.setForeground(new Color(140, 150, 165));
        vsLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        vsLabel.setBorder(BorderFactory.createEmptyBorder(30, 0, 30, 0));

        p2RoleLabel = new JLabel("[골키퍼]", SwingConstants.CENTER);
        p2Card = createFieldPlayerCard("PLAYER 2", p2Name, p2RoleLabel, false);

        leftPanel.add(Box.createVerticalGlue());
        leftPanel.add(p1Card);
        leftPanel.add(vsLabel);
        leftPanel.add(p2Card);
        leftPanel.add(Box.createVerticalGlue());
        rootPanel.add(leftPanel, BorderLayout.WEST);

        // 중앙 경기장 패널
        JPanel fieldPanel = new JPanel(new BorderLayout(10, 10));
        fieldPanel.setBackground(new Color(62, 117, 68)); // 경기장색
        fieldPanel.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(new Color(110, 160, 115), 2, true),
                BorderFactory.createEmptyBorder(15, 25, 20, 25)
        ));
        rootPanel.add(fieldPanel, BorderLayout.CENTER);

        // 골대, 골키퍼, 축구공, 공격수 위치

        // 골대 박스

        // 하단 방향 선택 영역

        // 우측 채팅 패널
        JPanel chatPanel = new JPanel(new BorderLayout(0, 10));
        chatPanel.setBackground(new Color(18, 20, 24));
        chatPanel.setPreferredSize(new Dimension(280, 580));
        chatPanel.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(new Color(70, 75, 85), 1, true),
                BorderFactory.createEmptyBorder(15, 12, 12, 12)
        ));

        chatArea = new JTextArea();
        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setBackground(new Color(18, 20, 24));
        chatArea.setForeground(new Color(220, 225, 235));
        chatArea.setFont(new Font("맑은 고딕", Font.PLAIN, 14));

        JScrollPane chatScroll = new JScrollPane(chatArea);
        chatScroll.setBorder(null);
        chatPanel.add(chatScroll, BorderLayout.CENTER);

        JPanel chatInputPanel = new JPanel(new BorderLayout(8, 0));
        chatInputPanel.setOpaque(false);

        chatInput = new JTextField();
        chatInput.setBackground(new Color(30, 34, 42));
        chatInput.setForeground(Color.WHITE);
        chatInput.setCaretColor(Color.WHITE);
        chatInput.setFont(new Font("맑은 고딕", Font.PLAIN, 14));
        chatInput.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(new Color(70, 75, 85), 1, true),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
        ));

        chatSendBtn = new JButton("전송");
        chatSendBtn.setBackground(new Color(95, 155, 220));
        chatSendBtn.setForeground(new Color(20, 25, 35));
        chatSendBtn.setFont(new Font("맑은 고딕", Font.BOLD, 14));
        chatSendBtn.setFocusPainted(false);

        chatInput.addActionListener(e -> sendChatMessage());
        chatSendBtn.addActionListener(e -> sendChatMessage());

        chatInputPanel.add(chatInput, BorderLayout.CENTER);
        chatInputPanel.add(chatSendBtn, BorderLayout.EAST);
        chatPanel.add(chatInputPanel, BorderLayout.SOUTH);

        rootPanel.add(chatPanel, BorderLayout.EAST);
        add(rootPanel);
    }

    // 선수 정보 카드
    private JPanel createFieldPlayerCard(String playerTitle, String name, JLabel roleLbl, boolean isBlueBorder) {
        JPanel card = new JPanel(new GridLayout(3, 1, 0, 5));
        card.setMaximumSize(new Dimension(220, 145));
        card.setPreferredSize(new Dimension(220, 145));
        card.setBackground(new Color(18, 20, 24));
        card.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(isBlueBorder ? new Color(75, 145, 220) : new Color(75, 80, 90), 2, true),
                BorderFactory.createEmptyBorder(15, 10, 15, 10)
        ));

        JLabel titleLbl = new JLabel(playerTitle, SwingConstants.CENTER);
        titleLbl.setFont(new Font("Dialog", Font.BOLD, 17));
        titleLbl.setForeground(new Color(220, 225, 235));

        JLabel nameLbl = new JLabel(name, SwingConstants.CENTER);
        nameLbl.setFont(new Font("맑은 고딕", Font.BOLD, 17));
        nameLbl.setForeground(Color.WHITE);

        roleLbl.setFont(new Font("맑은 고딕", Font.BOLD, 16));
        roleLbl.setForeground(new Color(180, 190, 205));

        card.add(titleLbl);
        card.add(nameLbl);
        card.add(roleLbl);
        return card;
    }



    private void sendChatMessage() {
        String text = chatInput.getText().trim();
        if (!text.isEmpty()) {
            // GameServer의 ClientHandler가 처리하는 방 채팅 명령 형식
            networkSender.accept("CHAT " + text);
            chatInput.setText("");
        }
    }

    public void appendChat(String msg) {
        chatArea.append(msg + "\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }

    // 서버 메시지 처리
    public void handleServerMessage(String msg) {
        String[] parts = msg.split("\\|");
        String cmd = parts[0];

        switch (cmd) {
            case "CHAT":
                // CHAT|보낸사람|내용
                appendChat("[" + parts[1] + "] " + parts[2]);
                break;
        }
    }
}
