package Client;

import InGame.ScoreBoardPanel;
import InGame.PlayerCard;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.Locale;
import java.util.function.Consumer;

// 실제 경기 화면을 관리한다. 서버 메시지에 따라 화면을 갱신하고 사용자 선택을 서버에 전달한다.
public class GameFieldRoom extends JFrame {
    // 내 닉네임과 두 플레이어의 이름을 저장한다. 점수 표시 순서는 p1, p2로 고정한다.
    private final String userName, p1Name, p2Name;
    // 실제 서버 또는 테스트 코드로 메시지를 전달하는 콜백이다.
    private final Consumer<String> networkSender;
    // 경기 종료 후 게임 방 대기실로 돌아가기 위한 콜백이다.
    private final Runnable onGameEndCallback;
    // 서버에 전달할 방향 값과 화면에 표시할 한글 이름을 같은 순서로 관리한다.
    private final String[] directions = {"LEFT", "CENTER", "RIGHT"};
    private final String[] labels = {"왼쪽", "가운데", "오른쪽"};
    private final JButton[] cards = new JButton[3];
    private final JLabel status = new JLabel("라운드 시작 대기", SwingConstants.CENTER);
    private final JLabel revealed = new JLabel(" ", SwingConstants.CENTER);
    private final JButton next = new JButton("다음 라운드 (Enter)");
    private ScoreBoardPanel scoreBoardPanel;
    private PlayerCard p1Card, p2Card;
    private ChatPanel chatPanel;
    private Field field;
    private JPanel cardRow;
    private String currentAttacker;
    // 내 공격 여부, 선택 가능 여부, 결과 표시 여부, 다음 요청 전송 여부, 경기 종료 여부를 관리한다.
    private boolean myAttack, canSelect, resultShown, nextSent, finished;
    // 현재 라운드와 선택한 카드 번호를 저장한다. -1은 아직 선택하지 않았다는 뜻이다.
    private int round, selected = -1;
    private final JLabel timerLabel = new JLabel("--", SwingConstants.CENTER);
    private Timer turnTimer;
    private Timer resultTimer;
    private String pendingGameOver;
    private boolean resultHold;
    // 나노초 단위 종료 시각을 저장하여 타이머 호출 간격이 달라져도 남은 시간을 계산한다.
    private long deadline;
    private boolean turnStarted;
    // 공격·수비 전환 및 결과 표시 후 게임 화면으로 키보드 포커스를 되돌린다.
    private void focusGame() {
        getRootPane().setFocusable(true);
        getRootPane().requestFocusInWindow();
        SwingUtilities.invokeLater(() -> {
            if (isActive()) getRootPane().requestFocusInWindow();
        });
    }

    // 현재 선택권을 가진 클라이언트만 10초 후 자동 선택한다.
    private void startTurnTimer() {
        if (turnStarted || finished || resultShown) return;
        turnStarted = true;
        // 현재 시각에 10초를 더해 선택 제한 시간을 설정한다.
        deadline = System.nanoTime() + 10_000_000_000L;
        timerLabel.setText("10초"); timerLabel.setForeground(Color.WHITE);
        // 100ms마다 남은 시간을 확인하고 2초 이하이면 빨간색으로 표시한다.
        turnTimer = new Timer(100, e -> {
            int remaining = (int)Math.max(0, Math.ceil((deadline-System.nanoTime())/1_000_000_000.0));
            timerLabel.setText(remaining + "초");
            timerLabel.setForeground(remaining <= 2 ? new Color(255,75,75) : Color.WHITE);
            // 시간이 끝나면 아직 선택 가능한 경우 세 방향 중 하나를 무작위로 확정한다.
            if (remaining == 0) {
                stopTurnTimer();
                if (canSelect && !finished && !resultShown)
                    choose(java.util.concurrent.ThreadLocalRandom.current().nextInt(3));
            }
        });
        turnTimer.start();
    }
    // 선택 완료 또는 턴 종료 시 타이머를 정지하고 시간 표시를 초기화한다.
    private void stopTurnTimer() {
        if (turnTimer != null) { turnTimer.stop(); turnTimer = null; }
        timerLabel.setText("--"); timerLabel.setForeground(Color.WHITE);
    }
    // 창을 닫을 때 타이머도 정지하여 불필요한 동작을 방지한다.
    @Override public void dispose() { stopTurnTimer(); stopResultTimer(); SoundManager.stop("background.wav"); super.dispose(); }

    private void stopResultTimer() {
        if (resultTimer != null) { resultTimer.stop(); resultTimer = null; }
    }


    // 플레이어 정보와 콜백을 받아 경기 창을 생성한다.
    public GameFieldRoom(String roomId, String userName, String p1Name, String p2Name,
                         String firstAttacker, Consumer<String> networkSender, Runnable onGameEndCallback) {
        this.userName = userName; this.p1Name = p1Name; this.p2Name = p2Name;
        this.networkSender = networkSender; this.onGameEndCallback = onGameEndCallback;
        currentAttacker = firstAttacker;
        setTitle("WINNING GOAL - " + userName);
        setSize(1200, 750); setMinimumSize(new Dimension(1000, 650));
        setLocationRelativeTo(null); setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        buildGUI(); updateRoles(); updateCards(); setVisible(true); SoundManager.play("background.wav");
    }

    // 상단 점수판과 타이머, 왼쪽 플레이어 정보, 중앙 경기장과 카드, 오른쪽 채팅창을 배치한다.
    private void buildGUI() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(new Color(24, 27, 34));
        root.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        scoreBoardPanel = new ScoreBoardPanel(p1Name, p2Name);
        JPanel header = new JPanel(new BorderLayout()); header.setOpaque(false);
        // 양쪽 폭을 같게 유지하여 기존 점수판의 중앙 정렬을 보존한다.
        JPanel spacer = new JPanel(); spacer.setOpaque(false); spacer.setPreferredSize(new Dimension(95,58));
        header.add(spacer, BorderLayout.WEST);
        header.add(scoreBoardPanel, BorderLayout.CENTER);
        // 점수판 오른쪽에 남은 시간 표시 영역을 만든다.
        JPanel clock = new JPanel(new GridLayout(2,1)); clock.setOpaque(false);
        clock.setPreferredSize(new Dimension(95,58));
        JLabel clockTitle = new JLabel("남은 시간", SwingConstants.CENTER); clockTitle.setForeground(Color.LIGHT_GRAY);
        timerLabel.setFont(new Font("Dialog", Font.BOLD, 24)); timerLabel.setForeground(Color.WHITE);
        clock.add(clockTitle); clock.add(timerLabel); header.add(clock, BorderLayout.EAST);
        root.add(header, BorderLayout.NORTH);
        // 왼쪽에는 두 플레이어의 이름과 공격·수비 역할을 표시한다.
        JPanel left = new JPanel(); left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setPreferredSize(new Dimension(180, 400));
        p1Card = new PlayerCard("PLAYER 1", p1Name, "", true);
        p2Card = new PlayerCard("PLAYER 2", p2Name, "", false);
        JLabel vs = new JLabel("VS"); vs.setForeground(Color.WHITE); vs.setAlignmentX(Component.CENTER_ALIGNMENT);
        left.add(Box.createVerticalGlue()); left.add(p1Card); left.add(Box.createVerticalStrut(20));
        left.add(vs); left.add(Box.createVerticalStrut(20)); left.add(p2Card); left.add(Box.createVerticalGlue());
        root.add(left, BorderLayout.WEST);
        // 중앙에는 진행 안내, 경기 이미지, 방향 카드와 다음 라운드 버튼을 배치한다.
        JPanel center = new JPanel(new BorderLayout(6, 6)); center.setOpaque(false);
        status.setForeground(Color.WHITE); status.setFont(new Font("Dialog", Font.BOLD, 20));
        center.add(status, BorderLayout.NORTH);
        field = new Field(); center.add(field, BorderLayout.CENTER);
        // 결과 화면을 클릭해도 다음 라운드 요청 또는 대기실 복귀가 가능하다.
        field.addMouseListener(new MouseAdapter() { public void mouseClicked(MouseEvent e) { advance(); }});
        JPanel bottom = new JPanel(new BorderLayout(4, 4)); bottom.setOpaque(false);
        revealed.setForeground(Color.WHITE); bottom.add(revealed, BorderLayout.NORTH);
        JPanel row = new JPanel(new GridLayout(1, 3, 8, 0)); row.setOpaque(false); cardRow = row;
        // 세 방향 카드를 생성하거나 현재 역할과 선택 상태에 맞춰 갱신한다.
        for (int i=0;i<3;i++) {
            final int index=i; cards[i]=new JButton(); cards[i].setPreferredSize(new Dimension(110, 130));
            cards[i].setFocusable(false); cards[i].setFocusPainted(false); cards[i].addActionListener(e -> choose(index)); row.add(cards[i]);
        }
        bottom.add(row, BorderLayout.CENTER); next.addActionListener(e -> advance());
        next.setBackground(new Color(95, 155, 220));
        next.setForeground(Color.WHITE);
        next.setFont(new Font("맑은 고딕", Font.BOLD, 14));
        next.setFocusPainted(false);
        next.setFocusable(false); next.setVisible(false); bottom.add(next, BorderLayout.SOUTH); center.add(bottom, BorderLayout.SOUTH);
        root.add(center, BorderLayout.CENTER); chatPanel = new ChatPanel(networkSender); root.add(chatPanel, BorderLayout.EAST);
        setContentPane(root);
        // 방향키와 숫자키로 카드를 강조하고 Enter로 확정하거나 다음 라운드로 진행한다.
        bind("LEFT", () -> highlight(0)); bind("UP", () -> highlight(1)); bind("RIGHT", () -> highlight(2));
        bind("1", () -> highlight(0)); bind("2", () -> highlight(1)); bind("3", () -> highlight(2));
        bind("ENTER", () -> { if (resultShown || finished) advance(); else if (selected >= 0) choose(selected); });
    }

    // 채팅 입력 중에는 게임 단축키를 실행하지 않는다
    private void bind(String key, Runnable action) {
        JRootPane root = getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
        root.getActionMap().put(key, new AbstractAction() { public void actionPerformed(ActionEvent e) {
            if (!(KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() instanceof javax.swing.text.JTextComponent)) action.run();
        }});
    }
    // 키보드로 카드 테두리만 강조한다. 이 단계에서는 서버에 선택을 보내지 않는다.
    private void highlight(int index) { if (canSelect) { selected=index; updateCards(); } }
    // 선택권이 있을 때만 카드를 확정하고 타이머를 멈춘 뒤 SELECT_CARD 메시지를 전송한다.
    private void choose(int index) {
        if (!canSelect || finished) return;
        selected=index; canSelect=false; stopTurnTimer(); updateCards(); status.setText("선택 완료 · 상대방 대기");
        networkSender.accept("SELECT_CARD|" + directions[index]);
    }
    // 경기 종료 시 대기실로 복귀하고, 일반 결과 화면에서는 NEXT_ROUND를 한 번만 전송한다.
    private void advance() {
        if (finished) { dispose(); onGameEndCallback.run(); return; }
        if (!resultShown || nextSent || resultHold) return;
        stopResultTimer();
        nextSent=true; next.setEnabled(false); status.setText("상대방의 다음 라운드 요청 대기");
        networkSender.accept("NEXT_ROUND");
    }
    // 현재 공격자 이름을 기준으로 역할 표시와 경기장 배경을 변경한다.
    private void updateRoles() {
        myAttack=userName.equals(currentAttacker);
        p1Card.setRole(p1Name.equals(currentAttacker)?"[공격자]":"[수비자]");
        p2Card.setRole(p2Name.equals(currentAttacker)?"[공격자]":"[수비자]");
        field.load(myAttack?"attack_bg":"defense_bg");
    }
    // 클래스패스의 assets 폴더에서 PNG 이미지를 읽는다. 파일이 없으면 null을 반환한다.
    private static ImageIcon icon(String name) {
        java.net.URL url=GameFieldRoom.class.getResource("/assets/"+name+".png");
        return url==null?null:new ImageIcon(url);
    }
    // 공격·수비에 맞는 카드 이미지, 선택 테두리 및 버튼 활성화 상태를 갱신한다.
    private void updateCards() {
        for (int i=0;i<3;i++) {
            JButton b=cards[i];
            ImageIcon img=icon((myAttack?"attack_":"defense_")+directions[i].toLowerCase(Locale.ROOT));
            ImageIcon scaled=img==null?null:new ImageIcon(img.getImage().getScaledInstance(112, 116, Image.SCALE_SMOOTH));
            // 비활성 상태에서도 카드 이미지가 유지되도록 disabledIcon도 지정한다.
            b.setIcon(scaled); b.setDisabledIcon(scaled); b.setText(img==null?labels[i]:"");
            b.setBackground(myAttack?new Color(150,35,45):new Color(20,105,70)); b.setForeground(Color.WHITE);
            b.setBorder(BorderFactory.createLineBorder(i==selected?Color.YELLOW:new Color(75,85,100), i==selected?4:1));
            b.setEnabled(canSelect); b.setToolTipText(labels[i]);
        }
    }
    // 새 라운드의 선택 및 결과 상태를 초기화한다. 공격자에게 먼저 선택권을 준다.
    public void onRoundStart(int round, String attackerName, String defenderName) {
        stopResultTimer();
        resultHold=false; pendingGameOver=null;
        stopTurnTimer(); turnStarted=false;
        this.round=round; currentAttacker=attackerName; selected=-1; resultShown=false; nextSent=false; finished=false;
        cardRow.setVisible(true); field.finalTitle=null; field.finalScore=null; updateRoles(); canSelect=myAttack; updateCards(); next.setVisible(false); revealed.setText(" ");
        status.setText(round+"라운드 · "+(myAttack?"슈팅 방향 선택":"공격자 선택 대기"));
        if (myAttack) startTurnTimer();
        focusGame();
    }
    // 서버가 확정한 공격·수비 방향과 결과를 받아 이미지와 점수판을 갱신한다.
    public void onRoundResult(String attack, String defense, String result, int p1Score, int p2Score) {
        if (resultShown || finished) return;
        stopTurnTimer(); canSelect=false; resultShown=true; updateCards();
        boolean goal="GOAL".equalsIgnoreCase(result.trim());
        String a=attack.trim().toLowerCase(Locale.ROOT), d=defense.trim().toLowerCase(Locale.ROOT);
        // 득점이면 공격·수비 방향 조합 이미지, 선방이면 해당 방향의 선방 이미지를 사용한다.
        field.load(goal?"goal_"+a+"_"+d:"save_"+a);
        scoreBoardPanel.recordRound(p1Name.equals(currentAttacker), goal, p1Score, p2Score);
        revealed.setText("공격 카드: "+directionLabel(attack)+"     수비 카드: "+directionLabel(defense));
        status.setText(goal?"GOAL!":"SAVED!"); next.setText("다음 라운드 (Enter)"); next.setEnabled(false); next.setVisible(true); focusGame();
        // 결과를 최소 1.5초 보여 준 뒤 양쪽의 다음 라운드 요청을 보낸다.
        resultHold=true;
        resultTimer = new Timer(1500, e -> {
            resultHold=false;
            if (pendingGameOver != null) {
                String message=pendingGameOver; pendingGameOver=null;
                handleServerMessage(message);
            } else advance();
        });
        resultTimer.setRepeats(false);
        resultTimer.start();
    }
    // 통신용 영문 방향 값을 화면용 한글 이름으로 변환한다.
    private String directionLabel(String value) { for(int i=0;i<3;i++) if(directions[i].equals(value)) return labels[i]; return value; }
    // 경기 중 채팅 메시지를 오른쪽 채팅창에 추가한다.
    public void appendChat(String msg) { chatPanel.appendChat(msg); }
    // 서버 메시지를 | 문자로 분리하고 명령 종류에 따라 경기 상태를 처리한다.
    public void handleServerMessage(String msg) {
        // Swing 화면 변경은 이벤트 처리 스레드에서 실행하도록 전달한다.
        if (!SwingUtilities.isEventDispatchThread()) { SwingUtilities.invokeLater(() -> handleServerMessage(msg)); return; }
        String[] p=msg.split("\\|",-1);
        try {
            switch(p[0]) {
                case "CHAT": chatPanel.handleServerMessage(msg); break;
                // 라운드 번호, 공격자, 수비자 정보를 받아 새 턴을 시작한다.
                case "ROUND_START": if(p.length>=4) onRoundStart(Integer.parseInt(p[1]),p[2],p[3]); break;
                // 공격자의 선택이 끝났다는 서버 신호를 받으면 수비자에게 선택권과 타이머를 부여한다.
                case "TURN_DEFENDER": if(!myAttack && !resultShown && selected<0) {canSelect=true; updateCards(); status.setText(round+"라운드 · 선방 방향 선택"); startTurnTimer(); focusGame();} break;
                // 양쪽 선택과 결과, 두 플레이어 점수를 전달받는다.
                case "ROUND_RESULT": if(p.length>=6) onRoundResult(p[1],p[2],p[3],Integer.parseInt(p[4]),Integer.parseInt(p[5])); break;
                // 서버가 보낸 승자와 최종 점수를 기준으로 경기 종료 화면을 구성한다.
                case "GAME_OVER": if(p.length>=4) {
                    // 서버 판정은 즉시 수신하되 마지막 슈팅 이미지를 먼저 표시한다.
                    if (resultHold) { pendingGameOver=msg; break; }
                    stopResultTimer();
                    stopTurnTimer(); finished=true; canSelect=false; updateCards(); scoreBoardPanel.setScores(Integer.parseInt(p[2]),Integer.parseInt(p[3]));
                    boolean draw = "DRAW".equals(p[1]);
                    boolean win = userName.equals(p[1]);
                    status.setText("경기 결과");
                    // 내 닉네임과 승자 이름을 비교하여 WIN 또는 LOSE 이미지를 선택한다.
                    field.load(draw ? "attack_bg" : win ? "final_win" : "final_lose");
                    field.finalTitle = draw ? "DRAW! 무승부" : p[1] + "님이 승리했습니다!";
                    field.finalScore = p[2] + " - " + p[3];
                    // 최종 결과에서는 방향 카드를 숨기고 대기실 복귀 버튼만 표시한다.
                    field.repaint(); cardRow.setVisible(false);
                    revealed.setText(" "); next.setText("게임 방 대기실 돌아가기 (Enter)");
                    next.setBackground(new Color(25,105,205)); next.setForeground(Color.WHITE);
                    next.setFont(new Font("Dialog",Font.BOLD,18)); next.setPreferredSize(new Dimension(220,48));
                    next.setEnabled(true); next.setVisible(true);
                    revalidate(); repaint(); focusGame();
                } break;
                case "ERROR": appendChat(msg); break;
            }
        } catch(NumberFormatException e) { appendChat("잘못된 서버 메시지: "+msg); }
    }
    // 경기장 및 결과 이미지를 직접 그리는 내부 패널이다.
    private static class Field extends JPanel {
        private Image image;
        private String finalTitle, finalScore;
        // 이미지를 교체하고 repaint를 호출하여 화면을 다시 그린다.
        void load(String name) { ImageIcon i=icon(name); image=i==null?null:i.getImage(); repaint(); }
        private void centered(Graphics2D g,String text,int w,int y) { g.drawString(text,(w-g.getFontMetrics().stringWidth(text))/2,y); }
        // 일반 경기 이미지는 비율을 유지하고, 종료 화면은 최종 점수와 승자 문구를 추가로 그린다.
        protected void paintComponent(Graphics g) {
            super.paintComponent(g); g.setColor(new Color(35,85,55)); g.fillRect(0,0,getWidth(),getHeight());
            // 최종 점수가 설정되어 있으면 경기 종료 화면 전용 배치를 사용한다.
            if(finalScore!=null) {
                Graphics2D gg=(Graphics2D)g.create();
                gg.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                gg.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                int w=getWidth(), h=getHeight();
                gg.setColor(new Color(12,23,40)); gg.fillRect(0,0,w,h);
                if(image!=null) {
                    int ih=Math.min(h-100,(int)((double)w*image.getHeight(null)/image.getWidth(null)));
                    gg.drawImage(image,0,0,w,Math.max(1,ih),this);
                }
                // 하단에 최종 점수 박스를 배치하고 승자 문구와 점수를 중앙 정렬한다.
                int bw=Math.min(300,w-20), by=h-100;
                gg.setColor(new Color(15,29,44)); gg.fillRoundRect((w-bw)/2,by,bw,92,18,18);
                gg.setColor(new Color(130,155,185)); gg.drawRoundRect((w-bw)/2,by,bw,92,18,18);
                gg.setColor(Color.WHITE); gg.setFont(new Font("Dialog",Font.BOLD,18));
                centered(gg,finalTitle,w,Math.max(22,by-12));
                centered(gg,"최종 스코어",w,by+25);
                gg.setFont(new Font("Dialog",Font.BOLD,42)); centered(gg,finalScore,w,by+73);
                gg.dispose(); return;
            }
            if(image!=null) { double scale=Math.min((double)getWidth()/image.getWidth(null),(double)getHeight()/image.getHeight(null)); int w=(int)(image.getWidth(null)*scale),h=(int)(image.getHeight(null)*scale); g.drawImage(image,(getWidth()-w)/2,(getHeight()-h)/2,w,h,this); }
        }
    }
}
