
package penaltyshootout;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

// 하나의 게임 방 정보를 관리하는 클래스
public class Room {
    private final int roomId;
    private final String roomName;
    private String host;
    private final int maxUsers;
    private final Set<String> users = ConcurrentHashMap.newKeySet();

    public Room(int id, String name, String host, int maxUsers) {
        this.roomId = id;
        this.roomName = name;
        this.host = host;
        this.maxUsers = maxUsers;
        users.add(host);
    }

    public int getRoomId() { return roomId; }
    public String getRoomName() { return roomName; }
    public String getHost() { return host; }
    public int getMaxUsers() { return maxUsers; }
    public Set<String> getUsers() { return users; }
    public int getUserCount() { return users.size(); }

    // 방의 인원이 가득 찼는지 확인
    public boolean isFull() {
        return users.size() >= maxUsers;
    }

    // 사용자를 방에 추가
    public boolean addUser(String nickname) {
        return !isFull() && users.add(nickname);
    }

    // 사용자를 방에서 제거하고 필요하면 방장 변경
    public void removeUser(String nickname) {
        users.remove(nickname);

        if (nickname.equals(host) && !users.isEmpty()) {
            host = users.iterator().next();
        }
    }

    public boolean isEmpty() {
        return users.isEmpty();
    }
}

