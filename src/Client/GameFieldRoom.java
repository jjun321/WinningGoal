package Client;

import InGame.ScoreBoardPanel;
import InGame.PlayerCard;
import InGame.FieldPanel;

import javax.swing.*;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.util.function.Consumer;

public class GameFieldRoom extends JFrame {
    // 카드 이미지 파일 경로를 여기에 지정하세요. 프로젝트 루트 기준 상대 경로입니다.
    private static final String OPPONENT_CARD_BACK_IMAGE = "images/cards/card-back.png";
    private static final String[] DIRECTION_CARD_IMAGES = {
            "images/cards/left.png", "images/cards/center.png", "images/cards/right.png"
    };
    private static final String[] OPPONENT_CARD_IMAGES = {
            "images/cards/opponent-left.png", "images/cards/opponent-center.png", "images/cards/opponent-right.png"
    };
    private String roomId;
    private String userName;
    private String p1Name, p2Name;
    private Consumer<String> networkSender;
    private Runnable onGameEndCallback;

    // 경기장 화면
    private FieldPanel fieldPanel;

    // 상단 배너
    private JLabel topBannerLabel;
    private JLabel roundScoreLabel;
    private ScoreBoardPanel scoreBoardPanel;
    private String currentAttacker;

    // 좌측 플레이어 카드
    private PlayerCard p1Card, p2Card;

    // 우측 채팅 UI
    private ChatPanel chatPanel;
    private JPanel cardArea;
    private JLabel opponentCard;
    private final java.util.List<JButton> directionCards = new java.util.ArrayList<>();

    // ScoreBoardPanel을 경기장 상단 배치
    private JPanel TopScoreBar() {
        JPanel topWrapper = new JPanel(new BorderLayout(12, 0));
        topWrapper.setOpaque(false);
        topWrapper.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));

        scoreBoardPanel = new ScoreBoardPanel(p1Name, p2Name);
        topWrapper.add(scoreBoardPanel, BorderLayout.CENTER);
        topWrapper.add(topBannerLabel, BorderLayout.EAST);
        return topWrapper;
    }

    // ROUND_START 수신 시 현재 라운드의 공격자(키커) 정보 갱신하는 메서드
    public void onRoundStart(int round, String attackerName, String defenderName) {
        this.currentAttacker = attackerName;
        updateFieldRole();
        // 카드 활성화 및 UI 전환
    }

    // ROUND_RESULT 수신 시 골/선방 여부에 맞춰 상단 동그라미와 점수를 갱신하는 메서드
    public void onRoundResult(String attackerCard, String defenderCard, String result) {
        boolean attackerIsTeamA = currentAttacker.equals(p1Name);

        if (result.equals("GOAL")) {
            // 골을 넣으면 공격 팀(키커)의 동그라미 채우기 + 점수 1점 증가
            scoreBoardPanel.recordGoal(attackerIsTeamA);
        } else if (result.equals("SAVED")) {
            // 막으면 수비 팀(골키퍼)의 동그라미 채우기 + 점수 변동 없음
            boolean defenderIsTeamA = !attackerIsTeamA;
            scoreBoardPanel.recordSave(defenderIsTeamA);
        }
    }

    public GameFieldRoom(String roomId, String userName, String p1Name, String p2Name,
                         String firstAttacker, Consumer<String> networkSender, Runnable onGameEndCallback) {
        this.roomId = roomId;
        this.userName = userName;
        this.p1Name = p1Name;
        this.p2Name = p2Name;
        this.currentAttacker = firstAttacker;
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

        // 경기 상태 및 점수판 헤더
        topBannerLabel = new JLabel("제한시간:   ", SwingConstants.RIGHT);
        topBannerLabel.setFont(new Font("맑은 고딕", Font.BOLD, 20));
        topBannerLabel.setForeground(new Color(20, 25, 35));
        JPanel topBar = TopScoreBar();
        topBar.setBackground(new Color(165, 195, 232));
        topBar.setPreferredSize(new Dimension(1160, 70));
        rootPanel.add(topBar, BorderLayout.NORTH);

        // 좌측 플레이어 정보 패널 (닉네임/현재 역할)
        JPanel leftPanel = new JPanel();
        leftPanel.setOpaque(false);
        leftPanel.setLayout(new BoxLayout(leftPanel, BoxLayout.Y_AXIS));
        leftPanel.setPreferredSize(new Dimension(230, 580));

        p1Card = new PlayerCard("PLAYER 1", p1Name, "[키커]", true);

        JLabel vsLabel = new JLabel("VS", SwingConstants.CENTER);
        vsLabel.setFont(new Font("Dialog", Font.BOLD, 26));
        vsLabel.setForeground(new Color(140, 150, 165));
        vsLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        vsLabel.setBorder(BorderFactory.createEmptyBorder(30, 0, 30, 0));

        p2Card = new PlayerCard("PLAYER 2", p2Name, "[골키퍼]", false);

        leftPanel.add(Box.createVerticalGlue());
        leftPanel.add(p1Card);
        leftPanel.add(vsLabel);
        leftPanel.add(p2Card);
        leftPanel.add(Box.createVerticalGlue());
        rootPanel.add(leftPanel, BorderLayout.WEST);

        // 중앙 경기장 패널
        fieldPanel = new FieldPanel();
        fieldPanel.setAttacking(userName.equals(currentAttacker));
        fieldPanel.setLayout(new BorderLayout(10, 10));
        fieldPanel.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(new Color(110, 160, 115), 2, true),
                BorderFactory.createEmptyBorder(15, 25, 20, 25)
        ));
        fieldPanel.setLayout(new GridBagLayout());
        cardArea = new JPanel(new GridBagLayout());
        cardArea.setOpaque(false);
        GridBagConstraints cards = new GridBagConstraints();
        cards.gridx = 0; cards.gridy = 0; cards.gridwidth = 3;
        cards.insets = new Insets(0, 12, 32, 12);
        opponentCard = createOpponentCard(OPPONENT_CARD_BACK_IMAGE);
        opponentCard.setToolTipText("상대 선택 카드");
        cardArea.add(opponentCard, cards);
        String[] directions = {"LEFT", "CENTER", "RIGHT"};
        String[] labels = {"왼쪽", "가운데", "오른쪽"};
        for (int i = 0; i < directions.length; i++) {
            JButton card = createCard(DIRECTION_CARD_IMAGES[i]);
            card.setToolTipText("찰 방향: " + labels[i]);
            final String direction = directions[i];
            card.addActionListener(e -> {
                for (JButton choice : directionCards) choice.setBorder(BorderFactory.createLineBorder(new Color(115, 130, 150), 2, true));
                card.setBorder(BorderFactory.createLineBorder(new Color(255, 205, 75), 4, true));
                if (networkSender != null) networkSender.accept("SHOOT|" + direction);
            });
            directionCards.add(card);
            cards.gridx = i; cards.gridy = 1; cards.gridwidth = 1;
            cards.insets = new Insets(0, 12, 0, 12);
            cardArea.add(card, cards);
        }
        fieldPanel.add(cardArea);
        rootPanel.add(fieldPanel, BorderLayout.CENTER);

        // 골대, 골키퍼, 축구공, 공격수 위치

        // 골대 박스

        // 하단 방향 선택 영역

        // 우측 채팅 패널
        chatPanel = new ChatPanel(networkSender);

        rootPanel.add(chatPanel, BorderLayout.EAST);
        add(rootPanel);
    }

    private JButton createCard(String imagePath) {
        JButton card = new JButton();
        card.setPreferredSize(new Dimension(130, 180));
        card.setBackground(new Color(45, 75, 105));
        card.setFocusPainted(false);
        card.setBorder(BorderFactory.createLineBorder(new Color(115, 130, 150), 2, true));
        setCardImage(card, imagePath);
        return card;
    }

    private JLabel createOpponentCard(String imagePath) {
        JLabel card = new JLabel("", SwingConstants.CENTER);
        card.setPreferredSize(new Dimension(130, 180));
        card.setOpaque(true);
        card.setBackground(new Color(70, 55, 85));
        card.setBorder(BorderFactory.createLineBorder(new Color(190, 165, 220), 3, true));
        setCardImage(card, imagePath);
        return card;
    }

    private void setCardImage(JComponent card, String imagePath) {
        java.io.File file = new java.io.File(imagePath);
        if (!file.isFile()) {
            System.err.println("카드 이미지를 찾을 수 없습니다: " + file.getAbsolutePath());
            return;
        }
        ImageIcon source = new ImageIcon(imagePath);
        Image scaled = source.getImage().getScaledInstance(126, 176, Image.SCALE_SMOOTH);
        if (card instanceof AbstractButton) ((AbstractButton) card).setIcon(new ImageIcon(scaled));
        else if (card instanceof JLabel) ((JLabel) card).setIcon(new ImageIcon(scaled));
    }

    private void revealOpponentCard(String direction) {
        int index = "LEFT".equals(direction) ? 0 : "CENTER".equals(direction) ? 1 : "RIGHT".equals(direction) ? 2 : -1;
        if (index >= 0) setCardImage(opponentCard, OPPONENT_CARD_IMAGES[index]);
    }

    private void updateFieldRole() {
        if (fieldPanel != null) {
            fieldPanel.setAttacking(userName.equals(currentAttacker));
        }
    }





    public void appendChat(String msg) {
        chatPanel.appendChat(msg);
    }

    public void handleServerMessage(String msg) {
        String[] parts = msg.split("\\|");
        String cmd = parts[0];

        switch (cmd) {
            case "ROUND_START":
                if (parts.length >= 4) {
                    onRoundStart(Integer.parseInt(parts[1]), parts[2], parts[3]);
                }
                break;
            case "ROUND_RESULT":
                if (parts.length >= 4) {
                    onRoundResult(parts[1], parts[2], parts[3]);
                    revealOpponentCard(parts[2]);
                }
                break;
            case "CHAT":
                // CHAT|보낸사람|내용
                chatPanel.handleServerMessage(msg);
                break;
        }
    }
}
