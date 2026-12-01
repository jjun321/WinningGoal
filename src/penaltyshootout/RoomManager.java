
package penaltyshootout;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

// 서버의 모든 방을 관리하는 클래스
public class RoomManager {
    private final Map<Integer, Room> rooms = new ConcurrentHashMap<>();
    private final AtomicInteger nextId = new AtomicInteger(1);

    // 새 방 생성
    public synchronized Room createRoom(String name, String host, int max) {
        int id = nextId.getAndIncrement();
        Room room = new Room(id, name, host, max);
        rooms.put(id, room);
        return room;
    }

    public Room getRoom(int id) {
        return rooms.get(id);
    }

    public Collection<Room> getRooms() {
        return rooms.values();
    }

    // 방 참가
    public synchronized boolean joinRoom(int id, String nickname) {
        Room room = rooms.get(id);
        return room != null && room.addUser(nickname);
    }

    // 방 퇴장 및 빈 방 삭제
    public synchronized Room leaveRoom(int id, String nickname) {
        Room room = rooms.get(id);

        if (room == null) return null;

        room.removeUser(nickname);

        if (room.isEmpty()) {
            rooms.remove(id);
            return null;
        }

        return room;
    }
}

