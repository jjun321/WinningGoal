package Client;

import InGame.ScoreBoardPanel;
import InGame.PlayerCard;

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
    private ScoreBoardPanel scoreBoardPanel;
    private String currentAttacker;

    // 좌측 플레이어 카드
    private PlayerCard p1Card, p2Card;

    // 중앙 경기장 UI
    private JPanel fieldPanel;

    // 우측 채팅 UI
    private ChatPanel chatPanel;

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
        chatPanel = new ChatPanel(networkSender);

        rootPanel.add(chatPanel, BorderLayout.EAST);
        add(rootPanel);
    }





    public void appendChat(String msg) {
        chatPanel.appendChat(msg);
    }

    public void handleServerMessage(String msg) {
        String[] parts = msg.split("\\|");
        String cmd = parts[0];

        switch (cmd) {
            case "CHAT":
                // CHAT|보낸사람|내용
                chatPanel.handleServerMessage(msg);
                break;
        }
    }
}
