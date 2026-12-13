package Server;

import Server.GameServer.GameRoomSession;
import Protocol.Protocol;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.Vector;

// 개별 클라이언트와의 소켓 통신을 전담
public class ClientHandler extends Thread {
    private Socket socket;
    private DataInputStream dis;
    private DataOutputStream dos;
    private Vector<ClientHandler> clients;      // 서버에 접속 중인 전체 클라이언트 목록
    private String nickname = "Guest";          // 테스트용 사용자 닉네임 (기본값: Guest)
    private volatile GameRoomSession currentRoom = null; // 현재 사용자가 입장해 있는 게임 방 세션

    public ClientHandler(Socket socket, Vector<ClientHandler> clients) {
        this.socket = socket;
        this.clients = clients;
        try {
            dis = new DataInputStream(socket.getInputStream());
            dos = new DataOutputStream(socket.getOutputStream());
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public String getNickname() {
        return nickname;
    }

    private synchronized void sendOne(String msg) throws IOException {
        dos.writeUTF(msg);
        dos.flush();
    }

    public void send(String msg) {
        try {
            sendOne(msg);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void broadcast(String msg) {
        for (ClientHandler ch : clients) {
            ch.send(msg);
        }
    }

    @Override
    public void run() {
        try {
            // 클라이언트가 연결을 끊기 전까지 지속적으로 메시지 수신
            while (true) {
                String line = dis.readUTF();
                System.out.println("from client: " + line);

                String[] packet = line.split("\\|", 2);
                String command = packet[0];
                String data = packet.length > 1 ? packet[1] : "";

                if (command.equals(Protocol.LOGIN)) {
                    // 로그인 처리 (형식: LOGIN 닉네임)
                    String inputName = data.trim();
                    if (inputName.isEmpty()) {
                        sendError("닉네임을 입력해 주세요.");
                        continue;
                    }
                    nickname = inputName;
                    System.out.println("[SYS] " + nickname + " 님이 로그인했습니다.");
                    send(Protocol.CHAT + "|시스템|" + nickname + " 환영합니다!");

                } else if (command.equals(Protocol.ROOM_LIST_REQUEST)) {
                    // 로비 방 목록 갱신 요청 처리
                    send(GameServer.getRoomListString());

                } else if (command.equals(Protocol.CREATE)) {
                    // 새 게임 방 생성 요청 처리 (형식: CREATE_ROOM 방이름)
                    if (currentRoom != null) {
                        sendError("현재 방에서 나간 뒤 새 방을 만들어 주세요.");
                        continue;
                    }
                    String roomName = data.trim();
                    if (roomName.isEmpty()) roomName = nickname + "의 방";

                    // 고유 방 번호 발급 후 새 방 세션을 생성하여 서버 방 목록에 등록 및 방장 입장 처리
                    String roomId = String.valueOf(GameServer.roomIdGenerator.getAndIncrement());
                    GameRoomSession newRoom = new GameRoomSession(roomId, roomName, this);
                    GameServer.rooms.put(roomId, newRoom);
                    this.currentRoom = newRoom;

                    send(Protocol.CREATE_SUCCESS + "|" + roomId + "|" + roomName);
                    newRoom.broadcastRoomState();
                    broadcastRoomList();

                } else if (command.equals(Protocol.JOIN)) {
                    // 기존 게임 방 입장 요청 처리 (형식: JOIN_ROOM 방ID)
                    String targetId = data.trim();
                    GameRoomSession targetRoom = GameServer.rooms.get(targetId);

                    // 방 존재 여부, 정원 초과(최대 2명), 게임 진행 중 여부 검증
                    if (targetRoom == null) {
                        send(Protocol.JOIN_FAIL + "|존재하지 않는 방입니다.");
                    } else if (targetRoom.isFull()) {
                        send(Protocol.JOIN_FAIL + "|인원이 가득 찼습니다.");
                    } else if (targetRoom.inGame) {
                        send(Protocol.JOIN_FAIL + "|이미 게임이 진행 중인 방입니다.");
                    } else if (currentRoom != null) {
                        send(Protocol.JOIN_FAIL + "|현재 입장한 방에서 먼저 나가 주세요.");
                    } else {
                        targetRoom.addPlayer(this);
                        this.currentRoom = targetRoom;
                        send(Protocol.JOIN_SUCCESS + "|" + targetId + "|" + targetRoom.roomName);
                        targetRoom.broadcastRoomState();
                        broadcastRoomList();
                    }

                } else if (command.equals(Protocol.LEAVE)) {
                    // 대기실 퇴장 요청 처리
                    if (currentRoom != null) {
                        GameRoomSession leavingRoom = currentRoom;
                        currentRoom = null;
                        leavingRoom.removePlayer(this);
                        broadcastRoomList();
                    }

                } else if (line.startsWith("SELECT_ORDER ")) {
                    // 대기실 선/후공 선택 동기화 (형식: SELECT_ORDER 선공 또는 후공)
                    if (currentRoom != null) {
                        String order = line.substring(13).trim();
                        currentRoom.selectOrder(this, order);
                    }

                } else if (line.startsWith("READY ")) {
                    // 대기실 준비 상태 및 선택 순서 변경 (형식: READY 준비여부|선택순서)
                    if (currentRoom != null) {
                        String readyData = line.substring(6).trim();
                        if (readyData.contains("|")) {
                            String[] parts = readyData.split("\\|", 2);

                            boolean ready = Boolean.parseBoolean(parts[0].trim());
                            String order = parts[1].trim();
                            currentRoom.setReady(this, ready, order);
                        }
                    }

                } else if (line.startsWith("SELECT_CARD|")) {
                    // 경기 중 슈팅 또는 방어 방향 선택 전달 (형식: SELECT_CARD|방향)
                    if (currentRoom != null) {
                        String choice = line.substring("SELECT_CARD|".length()).trim();
                        currentRoom.submitChoice(this, choice);
                    }

                } else if (command.equals("NEXT_ROUND")) {
                    if (currentRoom != null) {
                        currentRoom.requestNextRound(this);
                    }

                } else if (command.equals(Protocol.CHAT)) {
                    // 같은 방에 있는 플레이어끼리 채팅 메시지 전송 (형식: CHAT 채팅내용)
                    String text = data;
                    if (text.trim().isEmpty()) {
                        sendError("채팅 내용을 입력해 주세요.");
                        continue;
                    }
                    if (currentRoom != null) {
                        currentRoom.broadcastChat(nickname, text);
                    } else if (!text.trim().isEmpty()) {
                        broadcast(Protocol.CHAT + "|" + nickname + "|" + text);
                    }

                } else if (line.equals("QUIT")) {
                    // 클라이언트 정상 종료 요청 시 수신 루프 탈출
                    break;

                } else {
                    // 알 수 없는 명령에 오류 응답
                    sendError("알 수 없는 명령입니다: " + command);
                }
            }
        } catch (IOException e) {
            // 클라이언트 강제 종료 또는 네트워크 단절 시 예외 처리
            System.out.println("Connection lost: " + nickname + " / " + socket);
        } finally {
            // 연결 종료 시 자원 정리: 방에 들어가 있었다면 퇴장 처리 후 소켓과 클라이언트 목록에서 제거
            if (currentRoom != null) {
                GameRoomSession leavingRoom = currentRoom;
                currentRoom = null;
                leavingRoom.removePlayer(this);
                broadcastRoomList();
            }
            try { socket.close(); } catch (IOException ignored) {}
            clients.remove(this);
        }
    }

    // 오류 응답을 ERROR|메시지 형식으로 전송
    private void sendError(String message) {
        send(Protocol.ERROR + "|" + message);
    }

    private void broadcastRoomList() {
        String roomList = GameServer.getRoomListString();
        for (ClientHandler client : clients) {
            client.send(roomList);
        }
    }

    void closeRoom(GameRoomSession room) {
        if (currentRoom == room) {
            currentRoom = null;
            send(Protocol.ROOM_CLOSED);
        }
    }
}
