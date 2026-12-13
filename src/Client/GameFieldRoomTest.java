package Client;

import javax.swing.*;
import java.util.Random;

// 서버 없이 가상 상대와 5라운드를 진행하는 클라이언트 테스트
public class GameFieldRoomTest {
    private GameFieldRoom room;
    // 현재 테스트 라운드와 Player, CPU의 득점을 저장한다.
    private int round=1, a=0, b=0;
    // 현재 턴에서 공격자와 수비자가 선택한 방향을 저장한다.
    private String attack, defense;
    private final Random random=new Random();
    private final String[] directions={"LEFT","CENTER","RIGHT"};
    // 서버 연결 없이 Swing 이벤트 처리 스레드에서 테스트를 시작한다.
    public static void main(String[] args) { SwingUtilities.invokeLater(() -> new GameFieldRoomTest().start()); }
    // 실제 네트워크 전송 대신 receive 메서드를 연결해 가상 서버처럼 동작하게 한다.
    private void start() {
        room=new GameFieldRoom("TEST","Player","Player","CPU","Player",this::receive,()->System.out.println("테스트 종료"));
        room.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE); begin();
    }
    // CPU는 세 방향 중 하나를 무작위로 선택한다.
    private String cpu() { return directions[random.nextInt(3)]; }
    // 홀수 라운드는 Player 공격, 짝수 라운드는 CPU 공격으로 설정한다.
    private void begin() {
        boolean mine=round%2==1;
        room.handleServerMessage("ROUND_START|"+round+"|"+(mine?"Player|CPU":"CPU|Player"));
        // CPU가 공격할 때는 먼저 방향을 정한 후 수비 선택 신호를 보낸다.
        if(!mine) { attack=cpu(); room.handleServerMessage("TURN_DEFENDER"); }
    }
    // 클라이언트가 보낸 메시지를 받아 실제 서버 대신 결과 메시지를 생성한다.
    private void receive(String msg) {
        if(msg.startsWith("SELECT_CARD|")) {
            String choice=msg.substring(12); boolean mine=round%2==1;
            if(mine) { attack=choice; defense=cpu(); } else defense=choice;
            // 공격 방향과 수비 방향이 다르면 득점으로 판정하고 공격자 점수를 올린다.
            boolean goal=!attack.equals(defense); if(goal) { if(mine)a++; else b++; }
            // 양쪽 방향, 득점 여부, 현재 점수를 실제 서버 메시지와 같은 형식으로 전달한다.
            room.handleServerMessage("ROUND_RESULT|"+attack+"|"+defense+"|"+(goal?"GOAL":"SAVED")+"|"+a+"|"+b);
        } else if(msg.equals("NEXT_ROUND")) {
            // 현재 테스트는 총 5번의 슈팅 후 종료한다. 실제 경기 종료 조건은 서버에서 결정한다.
            if(round==10) room.handleServerMessage("GAME_OVER|"+(a==b?"DRAW":a>b?"Player":"CPU")+"|"+a+"|"+b);
            else { round++; begin(); }
        // 테스트 채팅은 입력한 메시지를 Player 이름으로 다시 전달한다.
        } else if(msg.startsWith("CHAT|")) room.handleServerMessage("CHAT|Player|"+msg.substring(5));
    }
}
