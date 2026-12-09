package InGame;

import javax.swing.*;
import java.awt.*;

public class ScoreBoardPanel extends JPanel {
    private String teamAName;
    private String teamBName;
    private int scoreA = 0;
    private int scoreB = 0;

    // 5라운드 결과를 저장하는 배열 (0: 미진행/실패 빈 원, 1: 골 득점 채움, 2: 선방 성공 채움)
    private final int[] teamAResults = new int[5];
    private final int[] teamBResults = new int[5];
    private int teamACount = 0;
    private int teamBCount = 0;

    // 팀 이름 및 초기 상태 설정 생성자
    public ScoreBoardPanel(String teamAName, String teamBName) {
        this.teamAName = teamAName;
        this.teamBName = teamBName;
        setPreferredSize(new Dimension(760, 58));
        setOpaque(false);
    }

    // 골을 넣었을 때 해당 팀의 다음 동그라미를 채우고 점수를 1점 올림
    public void recordGoal(boolean isTeamA) {
        if (isTeamA && teamACount < 5) {
            teamAResults[teamACount++] = 1; // 1: 골 성공 (파란색 채움)
            scoreA++;
        } else if (!isTeamA && teamBCount < 5) {
            teamBResults[teamBCount++] = 1; // 1: 골 성공 (빨간색 채움)
            scoreB++;
        }
        repaint();
    }

    // 수비(선방)에 성공했을 때 수비 팀의 다음 동그라미를 채움 (점수는 변동 없음)
    public void recordSave(boolean isTeamA) {
        if (isTeamA && teamACount < 5) {
            teamAResults[teamACount++] = 2; // 2: 선방 성공 (초록색 체크 원)
        } else if (!isTeamA && teamBCount < 5) {
            teamBResults[teamBCount++] = 2; // 2: 선방 성공 (초록색 체크 원)
        }
        repaint();
    }

    // 서버 점수를 기준으로 갱신하고 각 슈팅의 성공 여부를 기록한다.
    public void setScores(int a, int b) { scoreA = a; scoreB = b; repaint(); }
    // 공격한 플레이어의 슈팅 결과만 기록한다. 1은 득점, 3은 실패이며 점수는 서버 값을 사용한다.
    public void recordRound(boolean attackerA, boolean goal, int a, int b) {
        if (attackerA && teamACount < 5) teamAResults[teamACount++] = goal ? 1 : 3;
        if (!attackerA && teamBCount < 5) teamBResults[teamBCount++] = goal ? 1 : 3;
        // 서버 점수로 동기화하여 클라이언트에서 중복으로 점수를 올리지 않는다.
        setScores(a, b);
    }

    // 새 게임 시작 시 점수와 동그라미 기록을 모두 초기 상태로 리셋
    public void resetBoard() {
        scoreA = 0;
        scoreB = 0;
        teamACount = 0;
        teamBCount = 0;
        for (int i = 0; i < 5; i++) {
            teamAResults[i] = 0;
            teamBResults[i] = 0;
        }
        repaint();
    }

    // 상단 스코어보드 배경, 팀 박스, 5개 동그라미, 중앙 점수판을 직접 그리는 메서드
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int centerX = getWidth() / 2;
        int boxY = 8;
        int boxH = 42;

        // 1. 중앙 점수 박스 (예: 1 - 0)
        int scoreW = 110;
        int scoreX = centerX - (scoreW / 2);
        g2.setColor(new Color(18, 24, 34, 235));
        g2.fillRoundRect(scoreX, boxY, scoreW, boxH, 10, 10);
        g2.setColor(new Color(120, 135, 155));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(scoreX, boxY, scoreW, boxH, 10, 10);

        g2.setFont(new Font("Dialog", Font.BOLD, 24));
        g2.setColor(Color.WHITE);
        String scoreText = scoreA + " - " + scoreB;
        FontMetrics fm = g2.getFontMetrics();
        int textX = scoreX + (scoreW - fm.stringWidth(scoreText)) / 2;
        int textY = boxY + ((boxH - fm.getHeight()) / 2) + fm.getAscent();
        g2.drawString(scoreText, textX, textY);

        // 2. 왼쪽 팀 A 박스 (파란색 테두리 + 팀명 + 동그라미 5개)
        int teamW = 240;
        int teamAX = scoreX - teamW - 6;
        drawTeamBox(g2, teamAX, boxY, teamW, boxH, teamAName, teamAResults, new Color(45, 130, 230));

        // 3. 오른쪽 팀 B 박스 (빨간색 테두리 + 팀명 + 동그라미 5개)
        int teamBX = scoreX + scoreW + 6;
        drawTeamBox(g2, teamBX, boxY, teamW, boxH, teamBName, teamBResults, new Color(220, 65, 75));

        g2.dispose();
    }

    // 개별 팀 박스와 5개의 결과 동그라미(빈 원 / 골 채움 / 선방 채움)를 그리는 헬퍼 메서드
    private void drawTeamBox(Graphics2D g2, int x, int y, int w, int h, String name, int[] results, Color themeColor) {
        // 반투명 어두운 배경 및 팀 컬러 테두리
        g2.setColor(new Color(15, 22, 32, 220));
        g2.fillRoundRect(x, y, w, h, 10, 10);
        g2.setColor(themeColor);
        g2.setStroke(new BasicStroke(1.8f));
        g2.drawRoundRect(x, y, w, h, 10, 10);

        // 팀 이름 텍스트
        g2.setFont(new Font("맑은 고딕", Font.BOLD, 16));
        g2.setColor(Color.WHITE);
        g2.drawString(name, x + 16, y + 27);

        // 동그라미 5개 그리기
        int circleStartX = x + 95;
        int circleY = y + (h - 18) / 2;
        int diameter = 18;
        int gap = 24;

        for (int i = 0; i < 5; i++) {
            int cx = circleStartX + (i * gap);
            int state = results[i];

            if (state == 1) {
                // 골 득점: 팀 컬러로 동그라미 채우기
                g2.setColor(themeColor);
                g2.fillOval(cx, circleY, diameter, diameter);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(1.2f));
                g2.drawOval(cx, circleY, diameter, diameter);
            } else if (state == 2) {
                // 선방 성공: 초록색 원으로 채우기
                g2.setColor(new Color(46, 204, 113));
                g2.fillOval(cx, circleY, diameter, diameter);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawOval(cx, circleY, diameter, diameter);
            } else {
                // 미진행: 회색 테두리의 빈 원
                g2.setColor(new Color(130, 140, 155));
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawOval(cx, circleY, diameter, diameter);
            }
        }
    }
}