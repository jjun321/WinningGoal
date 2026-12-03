package Client;

import javax.swing.SwingUtilities;

public class GameFieldRoomTest {
    // 상단 스코어보드의 골(O 채움 + 득점)과 선방(O 채움) 동작을 확인하는 테스트 메인 메서드
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            GameFieldRoom room = new GameFieldRoom(
                    "TEST_ROOM",          // 방 ID
                    "Test",               // 현재 사용자
                    "TestPlayerA",        // 플레이어 1
                    "TestPlayerB",        // 플레이어 2
                    "선공",               // 선공자
                    message -> System.out.println("전송 메시지: " + message),
                    () -> System.out.println("게임 종료")
            );

            room.handleServerMessage("CHAT|가상 선수 B|테스트 메시지입니다.");

            // [테스트 1] 1라운드: TestPlayerA 공격 성공 (GOAL) -> TestPlayerA 첫 번째 원 파란색 채움, 점수 1 - 0
            room.handleServerMessage("ROUND_START|1|TestPlayerA|TestPlayerB");
            room.handleServerMessage("ROUND_RESULT|LEFT|RIGHT|GOAL|1|0");

            // [테스트 2] 2라운드: TestPlayerB 공격을 TestPlayerA가 선방 (SAVED) -> TestPlayerA 두 번째 원 초록색 채움, 점수 1 - 0 유지
            room.handleServerMessage("ROUND_START|2|TestPlayerB|TestPlayerA");
            room.handleServerMessage("ROUND_RESULT|CENTER|CENTER|SAVED|1|0");
        });
    }
}