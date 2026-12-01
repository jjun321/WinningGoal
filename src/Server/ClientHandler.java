package Server;

import Server.GameServer.GameRoomSession;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

// 개별 클라이언트와의 소켓 통신을 전담하는 스레드 클래스
class ClientHandler extends Thread {
    private Socket socket;
    private DataInputStream dis;
    private DataOutputStream dos;
    private Vector<ClientHandler> clients;      // 서버에 접속 중인 전체 클라이언트 목록
    private String nickname = "Guest";          // 사용자 닉네임 (기본값: Guest)
    private GameRoomSession currentRoom = null; // 현재 사용자가 입장해 있는 게임 방 세션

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

                if (line.startsWith("LOGIN ")) {
                    // 로그인 처리 (형식: LOGIN 닉네임)
                    String inputName = line.substring(6).trim();
                    if (!inputName.isEmpty()) nickname = inputName;
                    System.out.println("[SYS] " + nickname + " 님이 로그인했습니다.");
                    send("CHAT|시스템|" + nickname + " 환영합니다!");

                } else if (line.equals("REQUEST_ROOM_LIST")) {
                    // 로비 방 목록 갱신 요청 처리
                    send(GameServer.getRoomListString());

                } else if (line.startsWith("CREATE_ROOM ")) {
                    // 새 게임 방 생성 요청 처리 (형식: CREATE_ROOM 방이름)
                    String roomName = line.substring(12).trim();
                    if (roomName.isEmpty()) roomName = nickname + "의 방";

                    // 고유 방 번호 발급 후 새 방 세션을 생성하여 서버 방 목록에 등록 및 방장 입장 처리
                    String roomId = String.valueOf(GameServer.roomIdGenerator.getAndIncrement());
                    GameRoomSession newRoom = new GameRoomSession(roomId, roomName, this);
                    GameServer.rooms.put(roomId, newRoom);
                    this.currentRoom = newRoom;

                    send("CREATE_SUCCESS|" + roomId + "|" + roomName);
                    newRoom.broadcastRoomState();

                } else if (line.startsWith("JOIN_ROOM ")) {
                    // 기존 게임 방 입장 요청 처리 (형식: JOIN_ROOM 방ID)
                    String targetId = line.substring(10).trim();
                    GameRoomSession targetRoom = GameServer.rooms.get(targetId);

                    // 방 존재 여부, 정원 초과(최대 2명), 게임 진행 중 여부 검증
                    if (targetRoom == null) {
                        send("JOIN_FAIL|존재하지 않는 방입니다.");
                    } else if (targetRoom.isFull()) {
                        send("JOIN_FAIL|인원이 가득 찼습니다.");
                    } else if (targetRoom.inGame) {
                        send("JOIN_FAIL|이미 게임이 진행 중인 방입니다.");
                    } else {
                        targetRoom.addPlayer(this);
                        this.currentRoom = targetRoom;
                        send("JOIN_SUCCESS|" + targetId + "|" + targetRoom.roomName);
                        targetRoom.broadcastRoomState();
                    }

                } else if (line.equals("LEAVE_ROOM")) {
                    // 대기실 퇴장 요청 처리
                    if (currentRoom != null) {
                        currentRoom.removePlayer(this);
                        currentRoom = null;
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
                        String data = line.substring(6).trim();
                        if (data.contains("|")) {
                            String[] parts = data.split("\\|", 2);
                            boolean ready = Boolean.parseBoolean(parts[0].trim());
                            String order = parts[1].trim();
                            currentRoom.setReady(this, ready, order);
                        }
                    }

                } else if (line.startsWith("CHOICE ")) {
                    // 경기 중 승부차기 슈팅/방어 방향 선택 전달 (형식: CHOICE 선택방향)
                    if (currentRoom != null) {
                        String choice = line.substring(7).trim();
                        currentRoom.submitChoice(this, choice);
                    }

                } else if (line.startsWith("CHAT ")) {
                    // 같은 방에 있는 플레이어끼리 채팅 메시지 전송 (형식: CHAT 채팅내용)
                    String text = line.substring(5);
                    if (currentRoom != null) {
                        currentRoom.broadcastChat(nickname, text);
                    } else if (!text.trim().isEmpty()) {
                        broadcast("CHAT|" + nickname + "|" + text);
                    }

                } else if (line.equals("QUIT")) {
                    // 클라이언트 정상 종료 요청 시 수신 루프 탈출
                    break;

                } else {
                    // 정의되지 않은 일반 문자열은 전체 시스템 메시지로 브로드캐스트
                    broadcast("[SYS] " + nickname + ": " + line);
                }
            }
        } catch (IOException e) {
            // 클라이언트 강제 종료 또는 네트워크 단절 시 예외 처리
            System.out.println("Connection lost: " + nickname + " / " + socket);
        } finally {
            // 연결 종료 시 자원 정리: 방에 들어가 있었다면 퇴장 처리 후 소켓과 클라이언트 목록에서 제거
            if (currentRoom != null) {
                currentRoom.removePlayer(this);
            }
            try { socket.close(); } catch (IOException ignored) {}
            clients.remove(this);
        }
    }
}
