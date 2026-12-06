package Client;

import InGame.ScoreBoardPanel;
import InGame.PlayerCard;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.Locale;
import java.util.function.Consumer;

public class GameFieldRoom extends JFrame {
    private final String userName, p1Name, p2Name;
    private final Consumer<String> networkSender;
    private final Runnable onGameEndCallback;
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
    private boolean myAttack, canSelect, resultShown, nextSent, finished;
    private int round, selected = -1;
    private final JLabel timerLabel = new JLabel("--", SwingConstants.CENTER);
    private Timer turnTimer;
    private long deadline;
    private boolean turnStarted;
    private void focusGame() {
        getRootPane().setFocusable(true);
        getRootPane().requestFocusInWindow();
        SwingUtilities.invokeLater(() -> {
            if (isActive()) getRootPane().requestFocusInWindow();
        });
    }

    // 현재 선택권을 가진 클라이언트만 5초 후 자동 선택한다.
    private void startTurnTimer() {
        if (turnStarted || finished || resultShown) return;
        turnStarted = true;
        deadline = System.nanoTime() + 5_000_000_000L;
        timerLabel.setText("5초"); timerLabel.setForeground(Color.WHITE);
        turnTimer = new Timer(100, e -> {
            int remaining = (int)Math.max(0, Math.ceil((deadline-System.nanoTime())/1_000_000_000.0));
            timerLabel.setText(remaining + "초");
            timerLabel.setForeground(remaining <= 2 ? new Color(255,75,75) : Color.WHITE);
            if (remaining == 0) {
                stopTurnTimer();
                if (canSelect && !finished && !resultShown)
                    choose(java.util.concurrent.ThreadLocalRandom.current().nextInt(3));
            }
        });
        turnTimer.start();
    }
    private void stopTurnTimer() {
        if (turnTimer != null) { turnTimer.stop(); turnTimer = null; }
        timerLabel.setText("--"); timerLabel.setForeground(Color.WHITE);
    }
    @Override public void dispose() { stopTurnTimer(); super.dispose(); }


    public GameFieldRoom(String roomId, String userName, String p1Name, String p2Name,
                         String firstAttacker, Consumer<String> networkSender, Runnable onGameEndCallback) {
        this.userName = userName; this.p1Name = p1Name; this.p2Name = p2Name;
        this.networkSender = networkSender; this.onGameEndCallback = onGameEndCallback;
        currentAttacker = firstAttacker;
        setTitle("WINNING GOAL - " + userName);
        setSize(1200, 750); setMinimumSize(new Dimension(1000, 650));
        setLocationRelativeTo(null); setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        buildGUI(); updateRoles(); updateCards(); setVisible(true);
    }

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
        JPanel clock = new JPanel(new GridLayout(2,1)); clock.setOpaque(false);
        clock.setPreferredSize(new Dimension(95,58));
        JLabel clockTitle = new JLabel("남은 시간", SwingConstants.CENTER); clockTitle.setForeground(Color.LIGHT_GRAY);
        timerLabel.setFont(new Font("Dialog", Font.BOLD, 24)); timerLabel.setForeground(Color.WHITE);
        clock.add(clockTitle); clock.add(timerLabel); header.add(clock, BorderLayout.EAST);
        root.add(header, BorderLayout.NORTH);
        JPanel left = new JPanel(); left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setPreferredSize(new Dimension(180, 400));
        p1Card = new PlayerCard("PLAYER 1", p1Name, "", true);
        p2Card = new PlayerCard("PLAYER 2", p2Name, "", false);
        JLabel vs = new JLabel("VS"); vs.setForeground(Color.WHITE); vs.setAlignmentX(Component.CENTER_ALIGNMENT);
        left.add(Box.createVerticalGlue()); left.add(p1Card); left.add(Box.createVerticalStrut(20));
        left.add(vs); left.add(Box.createVerticalStrut(20)); left.add(p2Card); left.add(Box.createVerticalGlue());
        root.add(left, BorderLayout.WEST);
        JPanel center = new JPanel(new BorderLayout(6, 6)); center.setOpaque(false);
        status.setForeground(Color.WHITE); status.setFont(new Font("Dialog", Font.BOLD, 20));
        center.add(status, BorderLayout.NORTH);
        field = new Field(); center.add(field, BorderLayout.CENTER);
        field.addMouseListener(new MouseAdapter() { public void mouseClicked(MouseEvent e) { advance(); }});
        JPanel bottom = new JPanel(new BorderLayout(4, 4)); bottom.setOpaque(false);
        revealed.setForeground(Color.WHITE); bottom.add(revealed, BorderLayout.NORTH);
        JPanel row = new JPanel(new GridLayout(1, 3, 8, 0)); row.setOpaque(false); cardRow = row;
        for (int i=0;i<3;i++) {
            final int index=i; cards[i]=new JButton(); cards[i].setPreferredSize(new Dimension(110, 130));
            cards[i].setFocusable(false); cards[i].setFocusPainted(false); cards[i].addActionListener(e -> choose(index)); row.add(cards[i]);
        }
        bottom.add(row, BorderLayout.CENTER); next.addActionListener(e -> advance());
        next.setFocusable(false); next.setVisible(false); bottom.add(next, BorderLayout.SOUTH); center.add(bottom, BorderLayout.SOUTH);
        root.add(center, BorderLayout.CENTER); chatPanel = new ChatPanel(networkSender); root.add(chatPanel, BorderLayout.EAST);
        setContentPane(root);
        bind("LEFT", () -> highlight(0)); bind("UP", () -> highlight(1)); bind("RIGHT", () -> highlight(2));
        bind("1", () -> highlight(0)); bind("2", () -> highlight(1)); bind("3", () -> highlight(2));
        bind("ENTER", () -> { if (resultShown || finished) advance(); else if (selected >= 0) choose(selected); });
    }

    // 채팅 입력 중에는 게임 단축키를 실행하지 않는다.
    private void bind(String key, Runnable action) {
        JRootPane root = getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
        root.getActionMap().put(key, new AbstractAction() { public void actionPerformed(ActionEvent e) {
            if (!(KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() instanceof javax.swing.text.JTextComponent)) action.run();
        }});
    }
    private void highlight(int index) { if (canSelect) { selected=index; updateCards(); } }
    private void choose(int index) {
        if (!canSelect || finished) return;
        selected=index; canSelect=false; stopTurnTimer(); updateCards(); status.setText("선택 완료 · 상대방 대기");
        networkSender.accept("SELECT_CARD|" + directions[index]);
    }
    private void advance() {
        if (finished) { dispose(); onGameEndCallback.run(); return; }
        if (!resultShown || nextSent) return;
        nextSent=true; next.setEnabled(false); status.setText("상대방의 다음 라운드 요청 대기");
        networkSender.accept("NEXT_ROUND");
    }
    private void updateRoles() {
        myAttack=userName.equals(currentAttacker);
        p1Card.setRole(p1Name.equals(currentAttacker)?"[공격자]":"[수비자]");
        p2Card.setRole(p2Name.equals(currentAttacker)?"[공격자]":"[수비자]");
        field.load(myAttack?"attack_bg":"defense_bg");
    }
    private static ImageIcon icon(String name) {
        java.net.URL url=GameFieldRoom.class.getResource("/assets/"+name+".png");
        return url==null?null:new ImageIcon(url);
    }
    private void updateCards() {
        for (int i=0;i<3;i++) {
            JButton b=cards[i];
            ImageIcon img=icon((myAttack?"attack_":"defense_")+directions[i].toLowerCase(Locale.ROOT));
            ImageIcon scaled=img==null?null:new ImageIcon(img.getImage().getScaledInstance(112, 116, Image.SCALE_SMOOTH));
            b.setIcon(scaled); b.setDisabledIcon(scaled); b.setText(img==null?labels[i]:"");
            b.setBackground(myAttack?new Color(150,35,45):new Color(20,105,70)); b.setForeground(Color.WHITE);
            b.setBorder(BorderFactory.createLineBorder(i==selected?Color.YELLOW:new Color(75,85,100), i==selected?4:1));
            b.setEnabled(canSelect); b.setToolTipText(labels[i]);
        }
    }
    public void onRoundStart(int round, String attackerName, String defenderName) {
        stopTurnTimer(); turnStarted=false;
        this.round=round; currentAttacker=attackerName; selected=-1; resultShown=false; nextSent=false; finished=false;
        cardRow.setVisible(true); field.finalTitle=null; field.finalScore=null; updateRoles(); canSelect=myAttack; updateCards(); next.setVisible(false); revealed.setText(" ");
        status.setText(round+"라운드 · "+(myAttack?"슈팅 방향 선택":"공격자 선택 대기"));
        if (myAttack) startTurnTimer();
        focusGame();
    }
    public void onRoundResult(String attack, String defense, String result, int p1Score, int p2Score) {
        if (resultShown || finished) return;
        stopTurnTimer(); canSelect=false; resultShown=true; updateCards();
        boolean goal="GOAL".equals(result);
        String a=attack.toLowerCase(Locale.ROOT), d=defense.toLowerCase(Locale.ROOT);
        field.load(goal?"goal_"+a+"_"+d:"save_"+a);
        scoreBoardPanel.recordRound(p1Name.equals(currentAttacker), goal, p1Score, p2Score);
        revealed.setText("공격 카드: "+directionLabel(attack)+"     수비 카드: "+directionLabel(defense));
        status.setText(goal?"GOAL!":"SAVED!"); next.setText("다음 라운드 (Enter)"); next.setEnabled(true); next.setVisible(true); focusGame();
    }
    private String directionLabel(String value) { for(int i=0;i<3;i++) if(directions[i].equals(value)) return labels[i]; return value; }
    public void appendChat(String msg) { chatPanel.appendChat(msg); }
    public void handleServerMessage(String msg) {
        if (!SwingUtilities.isEventDispatchThread()) { SwingUtilities.invokeLater(() -> handleServerMessage(msg)); return; }
        String[] p=msg.split("\\|",-1);
        try {
            switch(p[0]) {
                case "CHAT": chatPanel.handleServerMessage(msg); break;
                case "ROUND_START": if(p.length>=4) onRoundStart(Integer.parseInt(p[1]),p[2],p[3]); break;
                case "TURN_DEFENDER": if(!myAttack && !resultShown && selected<0) {canSelect=true; updateCards(); status.setText(round+"라운드 · 선방 방향 선택"); startTurnTimer(); focusGame();} break;
                case "ROUND_RESULT": if(p.length>=6) onRoundResult(p[1],p[2],p[3],Integer.parseInt(p[4]),Integer.parseInt(p[5])); break;
                case "GAME_OVER": if(p.length>=4) {
                    stopTurnTimer(); finished=true; canSelect=false; updateCards(); scoreBoardPanel.setScores(Integer.parseInt(p[2]),Integer.parseInt(p[3]));
                    boolean draw = "DRAW".equals(p[1]);
                    boolean win = userName.equals(p[1]);
                    status.setText("경기 결과");
                    field.load(draw ? "attack_bg" : win ? "final_win" : "final_lose");
                    field.finalTitle = draw ? "DRAW! 무승부" : p[1] + "님이 승리했습니다!";
                    field.finalScore = p[2] + " - " + p[3];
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
    private static class Field extends JPanel {
        private Image image;
        private String finalTitle, finalScore;
        void load(String name) { ImageIcon i=icon(name); image=i==null?null:i.getImage(); repaint(); }
        private void centered(Graphics2D g,String text,int w,int y) { g.drawString(text,(w-g.getFontMetrics().stringWidth(text))/2,y); }
        protected void paintComponent(Graphics g) {
            super.paintComponent(g); g.setColor(new Color(35,85,55)); g.fillRect(0,0,getWidth(),getHeight());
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
