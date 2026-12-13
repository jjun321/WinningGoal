package Protocol;

public class Protocol {
    // 요청
    public static final String LOGIN = "LOGIN";
    public static final String ROOM_LIST_REQUEST = "ROOM_LIST_REQUEST";
    public static final String CREATE = "CREATE";
    public static final String JOIN = "JOIN";
    public static final String LEAVE = "LEAVE";

    // 응답
    public static final String ROOM_LIST = "ROOM_LIST";
    public static final String CREATE_SUCCESS = "CREATE_SUCCESS";
    public static final String JOIN_SUCCESS = "JOIN_SUCCESS";
    public static final String JOIN_FAIL = "JOIN_FAIL";
    public static final String ROOM_CLOSED = "ROOM_CLOSED";
    public static final String ERROR = "ERROR";
    public static final String ORDER_CHANGE_BLOCKED = "ORDER_CHANGE_BLOCKED";

    public static final String CHAT = "CHAT";
}
