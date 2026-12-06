package Client;

import javax.swing.*;
import java.util.Random;

// 서버 없이 가상 상대와 5라운드를 진행하는 클라이언트 테스트.
public class GameFieldRoomTest {
    private GameFieldRoom room;
    private int round=1, a=0, b=0;
    private String attack, defense;
    private final Random random=new Random();
    private final String[] directions={"LEFT","CENTER","RIGHT"};
    public static void main(String[] args) { SwingUtilities.invokeLater(() -> new GameFieldRoomTest().start()); }
    private void start() {
        room=new GameFieldRoom("TEST","Player","Player","CPU","Player",this::receive,()->System.out.println("테스트 종료"));
        room.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE); begin();
    }
    private String cpu() { return directions[random.nextInt(3)]; }
    private void begin() {
        boolean mine=round%2==1;
        room.handleServerMessage("ROUND_START|"+round+"|"+(mine?"Player|CPU":"CPU|Player"));
        if(!mine) { attack=cpu(); room.handleServerMessage("TURN_DEFENDER"); }
    }
    private void receive(String msg) {
        if(msg.startsWith("SELECT_CARD|")) {
            String choice=msg.substring(12); boolean mine=round%2==1;
            if(mine) { attack=choice; defense=cpu(); } else defense=choice;
            boolean goal=!attack.equals(defense); if(goal) { if(mine)a++; else b++; }
            room.handleServerMessage("ROUND_RESULT|"+attack+"|"+defense+"|"+(goal?"GOAL":"SAVED")+"|"+a+"|"+b);
        } else if(msg.equals("NEXT_ROUND")) {
            if(round==5) room.handleServerMessage("GAME_OVER|"+(a==b?"DRAW":a>b?"Player":"CPU")+"|"+a+"|"+b);
            else { round++; begin(); }
        } else if(msg.startsWith("CHAT|")) room.handleServerMessage("CHAT|Player|"+msg.substring(5));
    }
}
