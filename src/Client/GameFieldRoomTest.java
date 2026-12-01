package Client;

import javax.swing.SwingUtilities;

public class GameFieldRoomTest {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            GameFieldRoom room = new GameFieldRoom(
                    "TEST_ROOM",          // 방 ID
                    "Test",       // 현재 사용자
                    "TestPlayerA",         // 플레이어 1
                    "TestPlayerB",         // 플레이어 2
                    "선공",                // 선공자
                    message -> System.out.println("전송 메시지: " + message),
                    () -> System.out.println("게임 종료")
            );

            room.handleServerMessage("CHAT|가상 선수 B|테스트 메시지입니다.");
        });
    }
}