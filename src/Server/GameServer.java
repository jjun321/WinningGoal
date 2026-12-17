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

    // 현재 생성된 방 목록을 문자열로 만들어 클라이언트에 전송함
    // 형식: ROOM_LIST|방ID,방이름,현재인원,최대인원,게임진행여부;...
    public static String getRoomListString() {
        List<String> tokens = new ArrayList<>();
        for (GameRoomSession r : GameServer.rooms.values()) {
            tokens.add(String.join(",",  r.roomId,  r.roomName,  String.valueOf(r.getPlayerCount()),  "2",  String.valueOf(r.inGame)
            ));
        }
        return Protocol.ROOM_LIST + "|" + String.join(";", tokens);
    }

    // 개별 방의 대기실 상태와 게임 세션을 관리함
    public static class GameRoomSession {
        public String roomId;
        public String roomName;
        public ClientHandler p1;
        public ClientHandler p2;
        private final ClientHandler host;

        public String p1Order = "선공";
        public String p2Order = "후공";
        public boolean p1Ready = false;
        public boolean p2Ready = false;
        public boolean inGame = false;

        private int round = 0, p1Score = 0, p2Score = 0;
        private boolean suddenDeath = false;
        private int p1ScoreBeforePair = 0, p2ScoreBeforePair = 0;
        private ClientHandler attacker;
        private String attackChoice, defenseChoice;
        private boolean awaitingDefender;
        private boolean awaitingNextRound;
        private boolean p1ReadyForNext, p2ReadyForNext;

        // 방 정보와 생성자를 설정함
        public GameRoomSession(String roomId, String roomName, ClientHandler creator) {
            this.roomId = roomId;
            this.roomName = roomName;
            this.p1 = creator;
            this.host = creator;
        }

        // 방 정원이 찼는지 확인함
        public synchronized boolean isFull() {
            return p1 != null && p2 != null;
        }

        // 현재 참가자 수를 반환함
        public synchronized int getPlayerCount() {
            int count = 0;
            if (p1 != null) count++;
            if (p2 != null) count++;
            return count;
        }

        // 플레이어를 추가하고 선공과 후공 순서를 배정함
        public synchronized void addPlayer(ClientHandler player) {
            if (p1 == null) {
                p1 = player;
                p1Order = p2Order.equals("선공") ? "후공" : "선공";
            } else if (p2 == null) {
                p2 = player;
                p2Order = p1Order.equals("선공") ? "후공" : "선공";
            }
        }

        // 플레이어를 제거하고 방 상태를 초기화한 뒤 변경 내용 전송함
        public synchronized void removePlayer(ClientHandler player) {
            if (player == host) {
                rooms.remove(roomId, this);
                ClientHandler remainingPlayer = p1 == player ? p2 : p1;
                p1 = null;
                p2 = null;
                p1Ready = false;
                p2Ready = false;
                inGame = false;
                if (remainingPlayer != null) {
                    remainingPlayer.closeRoom(this);
                }
                System.out.println("방 삭제 [" + roomId + "] " + roomName);
                return;
            }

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
                System.out.println("방 삭제 [" + roomId + "] " + roomName);
            } else {
                broadcastRoomState();
            }
        }

        // 대기실에서 선공 또는 후공을 선택하고 변경 상태 전송함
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

        // 플레이어의 준비 상태를 갱신함. 모두 준비되면 게임 시작함
        public synchronized void setReady(ClientHandler player, boolean ready, String order) {
            if (!selectOrder(player, order)) return;
            if (player == p1) p1Ready = ready;
            if (player == p2) p2Ready = ready;
            broadcastRoomState();

            if (p1 != null && p2 != null && p1Ready && p2Ready) {
                startGame();
            }
        }

        // 참가자 정보와 준비 상태를 전송함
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

        // 게임 시작 신호 전송함. 첫 라운드 시작함
        private void startGame() {
            inGame = true;
            round = p1Score = p2Score = 0;
            suddenDeath = false;
            awaitingNextRound = false;
            p1ReadyForNext = p2ReadyForNext = false;
            attackChoice = defenseChoice = null;
            String firstAttacker = p1Order.equals("선공") ? p1.getNickname() : p2.getNickname();

            String startMsg = String.join("|", "GAME_START", roomId, p1.getNickname(), p2.getNickname(), firstAttacker);
            p1.send(startMsg);
            p2.send(startMsg);

            nextRound();
        }

        // 경기 중 플레이어의 공격 또는 수비 방향 입력받아 처리함
        public synchronized void submitChoice(ClientHandler player, String direction) {
            if (!inGame || (player != p1 && player != p2)) return;
            String choice = direction.trim().toUpperCase(java.util.Locale.ROOT);
            if (!choice.matches("LEFT|CENTER|RIGHT")) {
                player.send(Protocol.ERROR + "|잘못된 방향입니다.");
                return;
            }
            if (player == attacker) {
                if (attackChoice != null || awaitingDefender) return;
                attackChoice = choice;
                awaitingDefender = true;
                (attacker == p1 ? p2 : p1).send("TURN_DEFENDER");
            } else {
                if (!awaitingDefender || defenseChoice != null) return;
                defenseChoice = choice;
                evaluateRound();
            }
        }

        // 공격과 수비 방향을 비교해 라운드 결과와 점수 전송함
        // 다음 라운드의 공격자를 정하고 양쪽 플레이어에게 시작 정보 전송함
        private void nextRound() {
            round++;
            ClientHandler firstAttacker = p1Order.equals("선공") ? p1 : p2;
            attacker = (round % 2 == 1) ? firstAttacker : (firstAttacker == p1 ? p2 : p1);
            attackChoice = null;
            defenseChoice = null;
            awaitingDefender = false;

            String message = "ROUND_START|" + round + "|" + attacker.getNickname()
                    + "|" + (attacker == p1 ? p2 : p1).getNickname();
            p1.send(message);
            p2.send(message);
        }
        private void evaluateRound() {
            boolean goal = !attackChoice.equals(defenseChoice);
            if (goal) {
                if (attacker == p1) p1Score++;
                else p2Score++;
            }
            String result = goal ? "GOAL" : "SAVED";
            String message = "ROUND_RESULT|" + attackChoice + "|" + defenseChoice + "|" + result + "|" + p1Score + "|" + p2Score;
            p1.send(message);
            p2.send(message);
            if (suddenDeath) {
                // 10라운드 이후 두 선수가 한 번씩 슛한 짝수 라운드에서 결과를 비교
                if (round % 2 == 0) {
                    boolean p1ScoredThisPair = p1Score > p1ScoreBeforePair;
                    boolean p2ScoredThisPair = p2Score > p2ScoreBeforePair;
                    if (p1ScoredThisPair != p2ScoredThisPair) {
                        endGame();
                        return;
                    }
                    p1ScoreBeforePair = p1Score;
                    p2ScoreBeforePair = p2Score;
                }
            }
            // 10라운드까지 진행한 뒤 점수를 비교해 승부가 나면 종료
                 else if (round >= 10) {
                if (p1Score == p2Score) {
                    // 10라운드까지 동점이라 서든데스 기준 점수를 저장하고 다음 라운드를 시작
                    suddenDeath = true;
                    p1ScoreBeforePair = p1Score;
                    p2ScoreBeforePair = p2Score;
                } else {
                    endGame();
                    return;
                }
            }
            awaitingNextRound = true;
            p1ReadyForNext = p2ReadyForNext = false;
        }

        public synchronized void requestNextRound(ClientHandler player) {
            if (!inGame || !awaitingNextRound || (player != p1 && player != p2)) return;
            if (player == p1) p1ReadyForNext = true;
            else p2ReadyForNext = true;
            if (p1ReadyForNext && p2ReadyForNext) {
                awaitingNextRound = false;
                nextRound();
            }
        }
        private void endGame() {
            String winner = p1Score == p2Score ? "DRAW" : p1Score > p2Score ? p1.getNickname() : p2.getNickname();
            String message = "GAME_OVER|" + winner + "|" + p1Score + "|" + p2Score;
            p1.send(message);
            p2.send(message);
            inGame = false;
            p1Ready = p2Ready = false;
        }

        // 방 참가자에게 채팅 메시지 전달함
        public void broadcastChat(String senderName, String text) {
            String msg = Protocol.CHAT + "|" + senderName + "|" + text;
            if (p1 != null) p1.send(msg);
            if (p2 != null) p2.send(msg);
        }
    }
}
