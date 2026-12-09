
package penaltyshootout;

// 클라이언트와 서버가 사용하는 통신 명령어
public class Protocol {
    public static final String NICK = "NICK";
    public static final String OK = "OK";
    public static final String ERROR = "ERROR";
    public static final String QUIT = "QUIT";

    public static final String CHAT = "CHAT";
    public static final String USER_LIST = "USER_LIST";

    public static final String ROOM_LIST = "ROOM_LIST";
    public static final String CREATE = "CREATE";
    public static final String JOIN = "JOIN";
    public static final String LEAVE = "LEAVE";
    public static final String ROOM_ENTER = "ROOM_ENTER";
    public static final String ROOM_LEFT = "ROOM_LEFT";
    public static final String ROOM_USERS = "ROOM_USERS";
    public static final String ROOM_CHAT = "ROOM_CHAT";
}
