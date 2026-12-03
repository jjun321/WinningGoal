package Server;

import Protocol.Protocol;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Vector;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class GameServer {
    public static final int PORT = 3000;

    private ServerSocket serverSocket;
    private final Vector<ClientHandler> clients = new Vector<>();
    public static final Map<String, GameRoomSession> rooms = new ConcurrentHashMap<>();
    public static final AtomicInteger roomIdGenerator = new AtomicInteger(1);

    public static void main(String[] args) {
        new GameServer().start();
    }

    public void start() {
        try {
            serverSocket = new ServerSocket(PORT);
            System.out.println("GameServer started on port " + PORT);

            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("New client connected: " + clientSocket);

                ClientHandler handler = new ClientHandler(clientSocket, clients);
                clients.add(handler);
                handler.start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // 현재 서버에 개설된 모든 방 정보를 직렬화하여 요청한 클라이언트에게 전송
    // 전송 포맷: ROOM_LIST|방ID,방이름,현재인원,최대인원,게임중여부;방ID,방이름,...
    // 방 목록의 ROOM_LIST 프로토콜 문자열로 변환
    public static String getRoomListString() {
        List<String> tokens = new ArrayList<>();
        for (GameRoomSession r : GameServer.rooms.values()) {
            tokens.add(String.join(",",  r.roomId,  r.roomName,  String.valueOf(r.getPlayerCount()),  "2",  String.valueOf(r.inGame)
            ));
        }
        return Protocol.ROOM_LIST + "|" + String.join(";", tokens);
    }

    // 개별 방의 대기실 상태 및 게임 세션을 관리하는 클래스
    public static class GameRoomSession {
        public String roomId;
        public String roomName;
        public ClientHandler p1;
        public ClientHandler p2;

        public String p1Order = "선공";
        public String p2Order = "후공";
        public boolean p1Ready = false;
        public boolean p2Ready = false;
        public boolean inGame = false;

        // 승부차기 인게임 상태 변수 추가 (라운드, 점수, 현재 키커, 각 플레이어 선택 방향 등)

        // 방 정보 설정 및 생성자 등록
        public GameRoomSession(String roomId, String roomName, ClientHandler creator) {
            this.roomId = roomId;
            this.roomName = roomName;
            this.p1 = creator;
        }

        // 방 정원 초과 여부 확인
        public synchronized boolean isFull() {
            return p1 != null && p2 != null;
        }

        // 참가자 수 반환
        public synchronized int getPlayerCount() {
            int count = 0;
            if (p1 != null) count++;
            if (p2 != null) count++;
            return count;
        }

        // 플레이어 추가 및 반대 순서 배정
        public synchronized void addPlayer(ClientHandler player) {
            if (p1 == null) {
                p1 = player;
                p1Order = p2Order.equals("선공") ? "후공" : "선공";
            } else if (p2 == null) {
                p2 = player;
                p2Order = p1Order.equals("선공") ? "후공" : "선공";
            }
        }

        // 플레이어 제거, 상태 초기화 및 변경 사항 전송
        public synchronized void removePlayer(ClientHandler player) {
            if (p1 == player) {
                p1 = p2;
                p1Order = "선공";
                p2 = null;
                p2Order = "후공";
            } else if (p2 == player) {
                p2 = null;
                p2Order = "후공";
            }

            p1Ready = false;
            p2Ready = false;
            inGame = false;

            if (getPlayerCount() == 0) {
                rooms.remove(roomId);
                System.out.println("빈 방 삭제됨: [" + roomId + "] " + roomName);
            } else {
                broadcastRoomState();
            }
        }

        // 대기실 선공/후공 선택 동기화
        // 공격 순서 반영, 상대 순서 지정 및 상태 전송
        // 한쪽이 준비 완료를 누른 상태에서 다른 쪽이 역할 바꿀 수 없음
        public synchronized boolean selectOrder(ClientHandler player, String order) {
            if (!"선공".equals(order) && !"후공".equals(order)) return false;

            String opponentOrder = order.equals("선공") ? "후공" : "선공";
            if (player == p1) {
                if (p2Ready && !p2Order.equals(opponentOrder)) {
                    player.send(Protocol.ORDER_CHANGE_BLOCKED);
                    return false;
                }
                p1Order = order;
                if (p2 != null) p2Order = opponentOrder;
            } else if (player == p2) {
                if (p1Ready && !p1Order.equals(opponentOrder)) {
                    player.send(Protocol.ORDER_CHANGE_BLOCKED);
                    return false;
                }
                p2Order = order;
                if (p1 != null) p1Order = opponentOrder;
            } else {
                return false;
            }
            broadcastRoomState();
            return true;
        }

        // 대기실 준비 상태 처리
        // 준비 상태 저장 및 양측 준비 완료 시 게임 시작
        public synchronized void setReady(ClientHandler player, boolean ready, String order) {
            if (!selectOrder(player, order)) return;
            if (player == p1) p1Ready = ready;
            if (player == p2) p2Ready = ready;
            broadcastRoomState();

            if (p1 != null && p2 != null && p1Ready && p2Ready) {
                startGame();
            }
        }

        // 참가자 정보와 준비 상태 전송
        public synchronized void broadcastRoomState() {
            String p1Name = (p1 != null) ? p1.getNickname() : "상대 대기 중...";
            String p2Name = (p2 != null) ? p2.getNickname() : "상대 대기 중...";
            String msg = String.join("|",
                    "ROOM_STATE",
                    p1Name, p1Order, String.valueOf(p1Ready),
                    p2Name, p2Order, String.valueOf(p2Ready)
            );
            if (p1 != null) p1.send(msg);
            if (p2 != null) p2.send(msg);
        }

        // 대기실 -> 경기장 화면 전환 신호 전송
        // 게임 상태 설정 및 시작 패킷 전송
        private void startGame() {
            inGame = true;
            String firstAttacker = p1Order.equals("선공") ? p1.getNickname() : p2.getNickname();

            String startMsg = String.join("|", "GAME_START", roomId, p1.getNickname(), p2.getNickname(), firstAttacker);
            p1.send(startMsg);
            p2.send(startMsg);

            // 첫 번째 라운드 시작 초기화 로직 작성
        }

        // 승부차기 게임 로직 구현 영역 (추후 작성)
        // 슈팅·방어 방향 접수 (게임 로직 미구현)
        public synchronized void submitChoice(ClientHandler player, String direction) {
            // 플레이어(p1 또는 p2)가 선택한 방향(왼쪽, 가운데, 오른쪽) 저장
            // 두 플레이어 모두 선택을 완료했는지 확인 후 evaluateRound() 호출
        }

        // 라운드 결과 계산 (미구현)
        private void evaluateRound() {
            // 키커와 골키퍼의 방향 비교 (같으면 SAVED, 다르면 GOAL)
            // 점수 갱신 및 클라이언트로 ROUND_RESULT 전송
            // 다음 라운드 진행(nextRound) 또는 5라운드 종료 시 endGame() 호출
        }

        // 다음 라운드 준비 및 시작 상태 전송 (미구현)
        private void nextRound() {
            // 공수 교대 및 클라이언트로 ROUND_START 전송
        }

        // 최종 결과 전송 및 게임 상태 초기화 (미구현)
        private void endGame() {
            // 최종 승패 판정 후 GAME_OVER 전송, 대기실 상태 초기화
        }

        // 방 참가자에게 채팅 전달
        public void broadcastChat(String senderName, String text) {
            String msg = Protocol.CHAT + "|" + senderName + "|" + text;
            if (p1 != null) p1.send(msg);
            if (p2 != null) p2.send(msg);
        }
    }
}
