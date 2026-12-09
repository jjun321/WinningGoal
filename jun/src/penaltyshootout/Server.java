
package penaltyshootout;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class Server {
    private static final int PORT = 5001;

    // 접속자 목록과 방 관리 객체
    private static final Map<String, ClientHandler> clients = new ConcurrentHashMap<>();
    private static final RoomManager roomManager = new RoomManager();

    public static void main(String[] args) {
        try (ServerSocket server = new ServerSocket(PORT)) {
            System.out.println("WINNING GOAL 서버 실행 중: " + PORT);

            while (true) {
                Socket socket = server.accept();
                new ClientHandler(socket).start();
            }
        } catch (Exception e) {
            System.out.println("서버 오류: " + e.getMessage());
        }
    }

    // 모든 접속자에게 메시지 전송
    private static void broadcast(String message) {
        for (ClientHandler client : clients.values()) {
            client.send(message);
        }
    }

    // 접속자 목록 갱신
    private static void broadcastUserList() {
        broadcast(Protocol.USER_LIST + "|" + String.join(",", clients.keySet()));
    }

    // 방 목록 갱신
    private static void broadcastRoomList() {
        StringBuilder list = new StringBuilder();

        for (Room room : roomManager.getRooms()) {
            if (list.length() > 0) list.append(";");

            list.append(room.getRoomId()).append(",")
                .append(room.getRoomName()).append(",")
                .append(room.getUserCount()).append(",")
                .append(room.getMaxUsers()).append(",")
                .append(room.getHost());
        }

        broadcast(Protocol.ROOM_LIST + "|" + list);
    }

    // 특정 방 사용자에게 메시지 전송
    private static void sendToRoom(Room room, String message) {
        if (room == null) return;

        for (String user : room.getUsers()) {
            ClientHandler client = clients.get(user);
            if (client != null) client.send(message);
        }
    }

    // 클라이언트 한 명의 통신을 담당
    static class ClientHandler extends Thread {
        private final Socket socket;
        private PrintWriter out;
        private BufferedReader in;
        private String nickname;
        private int roomId = -1;

        ClientHandler(Socket socket) {
            this.socket = socket;
        }

        // 해당 클라이언트에게 메시지 전송
        synchronized void send(String message) {
            if (out != null) {
                out.println(message);
                out.flush();
            }
        }

        public void run() {
            try {
                in = new BufferedReader(new InputStreamReader(
                        socket.getInputStream(), StandardCharsets.UTF_8));
                out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);

                // 최초 닉네임 등록
                while (true) {
                    String message = in.readLine();
                    if (message == null) return;

                    String[] p = message.split("\\|", 2);

                    if (p.length != 2 || !p[0].equals(Protocol.NICK)) {
                        send(Protocol.ERROR + "|잘못된 요청입니다.");
                        continue;
                    }

                    String name = p[1].trim();

                    if (name.isEmpty() || name.contains(",") || name.contains("|")) {
                        send(Protocol.ERROR + "|사용할 수 없는 닉네임입니다.");
                    } else if (clients.putIfAbsent(name, this) != null) {
                        send(Protocol.ERROR + "|이미 사용 중인 닉네임입니다.");
                    } else {
                        nickname = name;
                        send(Protocol.OK + "|접속 성공!");
                        break;
                    }
                }

                broadcastUserList();
                broadcastRoomList();

                // 클라이언트 명령 처리
                String message;
                while ((message = in.readLine()) != null) {
                    if (message.equals(Protocol.QUIT)) break;

                    String[] p = message.split("\\|", 2);
                    String command = p[0];
                    String data = p.length > 1 ? p[1] : "";

                    switch (command) {
                        case Protocol.CHAT:
                            if (roomId == -1 && !data.isEmpty()) {
                                broadcast(Protocol.CHAT + "|" + nickname + "|" + data);
                            }
                            break;

                        case Protocol.CREATE:
                            createRoom(data);
                            break;

                        case Protocol.JOIN:
                            joinRoom(data);
                            break;

                        case Protocol.LEAVE:
                            leaveRoom();
                            break;

                        case Protocol.ROOM_CHAT:
                            if (roomId != -1 && !data.isEmpty()) {
                                sendToRoom(roomManager.getRoom(roomId),
                                        Protocol.ROOM_CHAT + "|" + nickname + "|" + data);
                            }
                            break;
                    }
                }

            } catch (Exception e) {
                System.out.println("통신 오류: " + e.getMessage());
            } finally {
                leaveRoom();
                if (nickname != null) {
                    clients.remove(nickname, this);
                    broadcastUserList();
                    broadcastRoomList();
                    System.out.println(nickname + " 접속 종료");
                }

                try {
                    socket.close();
                } catch (IOException ignored) {}
            }
        }

        // 방 생성 처리
        private void createRoom(String data) {
            if (roomId != -1) {
                send(Protocol.ERROR + "|현재 방에서 먼저 나가주세요.");
                return;
            }

            String[] p = data.split("\\|", 2);
            if (p.length != 2) {
                send(Protocol.ERROR + "|방 정보를 확인해주세요.");
                return;
            }

            String name = p[0].trim();
            int max;

            try {
                max = Integer.parseInt(p[1]);
            } catch (NumberFormatException e) {
                send(Protocol.ERROR + "|인원 설정이 잘못되었습니다.");
                return;
            }

            if (name.isEmpty() || name.contains(",") || name.contains(";")
                    || (max != 2 && max != 4 && max != 8)) {
                send(Protocol.ERROR + "|방 이름 또는 인원 설정을 확인해주세요.");
                return;
            }

            Room room = roomManager.createRoom(name, nickname, max);
            roomId = room.getRoomId();

            send(Protocol.ROOM_ENTER + "|" + roomId + "|" + room.getRoomName());
            broadcastRoomList();
            sendToRoom(room, Protocol.ROOM_USERS + "|" + String.join(",", room.getUsers()));
        }

        // 방 참가 처리
        private void joinRoom(String data) {
            if (roomId != -1) {
                send(Protocol.ERROR + "|이미 방에 참가 중입니다.");
                return;
            }

            try {
                int id = Integer.parseInt(data);

                if (!roomManager.joinRoom(id, nickname)) {
                    send(Protocol.ERROR + "|방이 없거나 인원이 가득 찼습니다.");
                    return;
                }

                roomId = id;
                Room room = roomManager.getRoom(id);

                send(Protocol.ROOM_ENTER + "|" + id + "|" + room.getRoomName());
                broadcastRoomList();
                sendToRoom(room, Protocol.ROOM_USERS + "|" + String.join(",", room.getUsers()));

            } catch (NumberFormatException e) {
                send(Protocol.ERROR + "|잘못된 방 번호입니다.");
            }
        }

        // 방 퇴장 처리
        private void leaveRoom() {
            if (roomId == -1) return;

            int oldId = roomId;
            roomId = -1;

            Room room = roomManager.leaveRoom(oldId, nickname);

            send(Protocol.ROOM_LEFT + "|방에서 나왔습니다.");

            if (room != null) {
                sendToRoom(room, Protocol.ROOM_USERS + "|" + String.join(",", room.getUsers()));
            }

            broadcastRoomList();
        }
    }
}




