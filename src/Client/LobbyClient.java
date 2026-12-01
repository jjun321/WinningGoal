package Client;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.*;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

public class LobbyClient extends JFrame {
    private RoomListPanel roomListPanel;
    private Socket socket = null;
    private DataOutputStream out = null;
    private DataInputStream in = null;
    private String userName, ipAddress;
    private int portNumber;
    private Thread receiveThread = null;
    private GameRoom gameRoom = null;
    private JTextArea lobbyChatArea;
    private JTextField lobbyChatInput;
    private JPanel lobbyChatPanel;

    // 단독 실행 테스트용 main 메서드
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new LobbyClient("TestUser", "127.0.0.1", 3000));
    }

    public LobbyClient(String userName, String ipAddress, int portNumber) {
        this.userName = userName;
        this.ipAddress = ipAddress;
        this.portNumber = portNumber;

        setTitle("로비 클라이언트 - " + userName);
        setSize(1360, 720);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // 1. UI 먼저 생성
        buildLobbyUI();

        // 2. 서버 연결 및 수신 스레드 시작
        connectToServer();
        sendUserID();

        receiveThread = new ReceiveThread();
        receiveThread.start();

        // 3. 로비 최초 진입 시 방 목록 1회 요청
        roomListPanel.requestRoomList();
    }

    private void connectToServer() {
        try {
            socket = new Socket(ipAddress, portNumber);
            out = new DataOutputStream(socket.getOutputStream());
            in = new DataInputStream(socket.getInputStream());
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "서버 연결 실패: " + e.getMessage(), "연결 오류", JOptionPane.ERROR_MESSAGE);
            throw new RuntimeException(e);
        }
    }

    private class ReceiveThread extends Thread {
        @Override
        public void run() {
            while (receiveThread == Thread.currentThread()) {
                try {
                    String msg = in.readUTF(); // 문자열 수신
                    handleServerData(msg);
                } catch (IOException e) {
                    System.err.println("서버 수신 종료> " + e.getMessage());
                    break;
                }
            }
        }
    }

    private void handleServerData(String msg) {
        if (msg.startsWith("ROOM_LIST|")) {
            List<RoomListPanel.RoomInfo> parsedList = parseRoomListString(msg.substring("ROOM_LIST|".length()));
            SwingUtilities.invokeLater(() -> roomListPanel.updateRoomList(parsedList));
        } else if (msg.startsWith("CREATE_SUCCESS|") || msg.startsWith("JOIN_SUCCESS|")) {
            String[] parts = msg.split("\\|");
            String roomId = parts[1];
            String roomTitle = (parts.length >= 3) ? parts[2] : "승부차기 방 #" + roomId;
            SwingUtilities.invokeLater(() -> enterGameRoom(roomId, roomTitle));
        } else if (msg.startsWith("JOIN_FAIL|")) {
            String reason = msg.substring("JOIN_FAIL|".length());
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, reason, "입장 실패", JOptionPane.WARNING_MESSAGE));
        } else {
            // 대기실(ROOM_STATE) 및 경기장(GAME_START, ROUND_START, CHAT 등) 패킷은 GameRoom으로 전달
            if (msg.startsWith("CHAT|")) {
                SwingUtilities.invokeLater(() -> {
                    if (gameRoom != null) {
                        gameRoom.handleServerMessage(msg);
                    } else {
                        handleLobbyChatMessage(msg);
                    }
                });
            } else if (gameRoom != null) {
                SwingUtilities.invokeLater(() -> gameRoom.handleServerMessage(msg));
            }
        }
    }

    // 대기실 화면 전환
    private void enterGameRoom(String roomId, String roomTitle) {
        setVisible(false); // 로비 창 숨기기
        gameRoom = new GameRoom(roomId, roomTitle, userName, this::send, this::returnToLobby);
    }

    // 로비 화면 복귀
    public void returnToLobby() {
        if (gameRoom != null) {
            gameRoom.dispose();
            gameRoom = null;
        }
        setVisible(true); // 로비 창 다시 보이기
        roomListPanel.requestRoomList(); // 복귀 시 방 목록 1회 갱신
    }

    private List<RoomListPanel.RoomInfo> parseRoomListString(String payload) {
        List<RoomListPanel.RoomInfo> list = new ArrayList<>();
        if (payload == null || payload.trim().isEmpty()) {
            return list;
        }
        String[] roomTokens = payload.split(";");
        for (String token : roomTokens) {
            String[] fields = token.split(",");
            if (fields.length >= 5) {
                list.add(new RoomListPanel.RoomInfo(
                        fields[0],
                        fields[1],
                        Integer.parseInt(fields[2]),
                        Integer.parseInt(fields[3]),
                        Boolean.parseBoolean(fields[4])
                ));
            }
        }
        return list;
    }

    private void sendUserID() {
        send("LOGIN " + userName);
    }

    private synchronized void send(String msg) {
        try {
            if (out != null) {
                out.writeUTF(msg);
                out.flush();
            }
        } catch (IOException e) {
            System.err.println("클라이언트 전송 오류> " + e.getMessage());
        }
    }

    private void buildLobbyUI() {
        roomListPanel = new RoomListPanel();

        roomListPanel.setNetworkSender(this::send);

        roomListPanel.setOnRoomActionListener(new RoomListPanel.OnRoomActionListener() {
            @Override
            public void onCreateRoom(String roomName) {
                send("CREATE_ROOM " + roomName);
            }

            @Override
            public void onJoinRoom(String roomId) {
                send("JOIN_ROOM " + roomId);
            }
        });

        JPanel content = new JPanel(new GridLayout(1, 2, 12, 0));
        content.setBackground(new Color(24, 27, 34));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        content.add(roomListPanel);
        content.add(createLobbyChatPanel());
        add(content);
        setVisible(true);
    }

    private JPanel createLobbyChatPanel() {
        lobbyChatPanel = new JPanel(new BorderLayout(8, 8));
        lobbyChatPanel.setBackground(new Color(35, 41, 52));
        lobbyChatPanel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JLabel title = new JLabel("대기실 채팅");
        title.setFont(new Font("Dialog", Font.BOLD, 18));
        title.setForeground(new Color(155, 190, 230));

        lobbyChatArea = new JTextArea();
        lobbyChatArea.setEditable(false);
        lobbyChatArea.setLineWrap(true);
        lobbyChatArea.setBackground(new Color(45, 52, 64));
        lobbyChatArea.setForeground(Color.WHITE);
        lobbyChatArea.setFont(new Font("Dialog", Font.PLAIN, 14));

        lobbyChatInput = new JTextField();
        JButton sendButton = new JButton("전송");
        sendButton.setBackground(new Color(79, 151, 222));
        sendButton.setForeground(Color.WHITE);
        sendButton.setFocusPainted(false);
        sendButton.addActionListener(e -> sendLobbyChatMessage());
        lobbyChatInput.addActionListener(e -> sendLobbyChatMessage());

        JPanel input = new JPanel(new BorderLayout(5, 5));
        input.setOpaque(false);
        input.add(lobbyChatInput, BorderLayout.CENTER);
        input.add(sendButton, BorderLayout.EAST);
        lobbyChatPanel.add(title, BorderLayout.NORTH);
        lobbyChatPanel.add(new JScrollPane(lobbyChatArea), BorderLayout.CENTER);
        lobbyChatPanel.add(input, BorderLayout.SOUTH);
        return lobbyChatPanel;
    }

    private void sendLobbyChatMessage() {
        String message = lobbyChatInput.getText().trim();
        if (!message.isEmpty()) {
            send("CHAT " + message);
            lobbyChatInput.setText("");
        }
    }

    private void handleLobbyChatMessage(String message) {
        String[] parts = message.split("\\|", 3);
        if (parts.length == 3 && parts[0].equals("CHAT")) {
            lobbyChatArea.append("[" + parts[1] + "] " + parts[2] + "\n");
            lobbyChatArea.setCaretPosition(lobbyChatArea.getDocument().getLength());
        }
    }

    // RoomListPanel
    public static class RoomListPanel extends JPanel {
        public interface NetworkSender {
            void send(String msg);
        }

        public interface OnRoomActionListener {
            void onCreateRoom(String roomName);
            void onJoinRoom(String roomId);
        }

        private DefaultTableModel tableModel;
        private JTable roomTable;
        private JButton createRoomButton = new JButton("방 만들기");
        private JButton joinRoomButton = new JButton("선택한 방 참가");
        private JButton refreshButton = new JButton("새로고침");

        private List<RoomInfo> rooms = new ArrayList<>();
        private NetworkSender networkSender;
        private OnRoomActionListener roomActionListener;

        public RoomListPanel() {
            setLayout(new BorderLayout());
            setBackground(new Color(24, 27, 34));

            JLabel title = new JLabel("방 목록", SwingConstants.CENTER);
            title.setFont(new Font("Dialog", Font.BOLD, 40));
            title.setForeground(new Color(155, 190, 230));
            title.setBorder(BorderFactory.createEmptyBorder(20, 20, 10, 20));
            add(title, BorderLayout.NORTH);

            JPanel centerPanel = new JPanel(new BorderLayout());
            centerPanel.setOpaque(false);
            centerPanel.setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 20));

            String[] columnNames = {"방 이름", "인원", "상태"};
            tableModel = new DefaultTableModel(columnNames, 0) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };
            roomTable = new JTable(tableModel);
            roomTable.setFont(new Font("Dialog", Font.PLAIN, 16));
            roomTable.setRowHeight(40);
            roomTable.setBackground(new Color(45, 52, 64));
            roomTable.setForeground(Color.WHITE);
            roomTable.setSelectionBackground(new Color(79, 151, 222));
            roomTable.setSelectionForeground(Color.WHITE);
            roomTable.getTableHeader().setFont(new Font("Dialog", Font.BOLD, 18));
            roomTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

            JScrollPane scrollPane = new JScrollPane(roomTable);
            scrollPane.setBackground(Color.WHITE);
            centerPanel.add(scrollPane, BorderLayout.CENTER);

            add(centerPanel, BorderLayout.CENTER);

            JPanel bottomPanel = new JPanel();
            bottomPanel.setOpaque(false);
            bottomPanel.setBorder(BorderFactory.createEmptyBorder(10, 20, 20, 20));

            createRoomButton.setPreferredSize(new Dimension(150, 50));
            createRoomButton.setBackground(new Color(79, 151, 222));
            createRoomButton.setForeground(Color.WHITE);
            createRoomButton.setFont(new Font("Dialog", Font.BOLD, 16));

            joinRoomButton.setPreferredSize(new Dimension(150, 50));
            joinRoomButton.setBackground(new Color(79, 151, 222));
            joinRoomButton.setForeground(Color.WHITE);
            joinRoomButton.setFont(new Font("Dialog", Font.BOLD, 16));

            refreshButton.setPreferredSize(new Dimension(120, 50));
            refreshButton.setBackground(new Color(79, 151, 222));
            refreshButton.setForeground(Color.WHITE);
            refreshButton.setFont(new Font("Dialog", Font.BOLD, 16));

            bottomPanel.add(createRoomButton);
            bottomPanel.add(joinRoomButton);
            bottomPanel.add(refreshButton);

            add(bottomPanel, BorderLayout.SOUTH);

            createRoomButton.addActionListener(e -> showCreateRoomDialog());
            joinRoomButton.addActionListener(e -> joinSelectedRoom());
            refreshButton.addActionListener(e -> requestRoomList());

            roomTable.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent evt) {
                    if (evt.getClickCount() == 2 && !rooms.isEmpty()) {
                        joinSelectedRoom();
                    }
                }
            });

            updateRoomList(new ArrayList<>());
        }

        public void setNetworkSender(NetworkSender sender) {
            this.networkSender = sender;
        }

        public void setOnRoomActionListener(OnRoomActionListener listener) {
            this.roomActionListener = listener;
        }

        private void showCreateRoomDialog() {
            JPanel panel = new JPanel(new GridLayout(1, 2, 5, 5));
            JTextField roomNameField = new JTextField(15);

            panel.add(new JLabel("방 이름:"));
            panel.add(roomNameField);

            int result = JOptionPane.showConfirmDialog(
                    this,
                    panel,
                    "방 만들기",
                    JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE
            );

            if (result == JOptionPane.OK_OPTION) {
                String roomName = roomNameField.getText().trim();
                if (!roomName.isEmpty() && roomActionListener != null) {
                    roomActionListener.onCreateRoom(roomName);
                }
            }
        }

        private void joinSelectedRoom() {
            if (rooms.isEmpty()) return;

            int selectedRow = roomTable.getSelectedRow();
            if (selectedRow == -1) {
                JOptionPane.showMessageDialog(this,
                        "방을 선택해주세요!",
                        "알림",
                        JOptionPane.INFORMATION_MESSAGE);
                return;
            }

            if (selectedRow < rooms.size()) {
                RoomInfo room = rooms.get(selectedRow);
                if (roomActionListener != null) {
                    roomActionListener.onJoinRoom(room.roomId);
                }
            }
        }

        public void requestRoomList() {
            if (networkSender != null) {
                networkSender.send("REQUEST_ROOM_LIST");
            }
        }

        public void updateRoomList(List<RoomInfo> newRooms) {
            String selectedRoomId = null;
            int prevRow = roomTable.getSelectedRow();
            if (prevRow >= 0 && prevRow < this.rooms.size()) {
                selectedRoomId = this.rooms.get(prevRow).roomId;
            }

            this.rooms = new ArrayList<>(newRooms);
            tableModel.setRowCount(0);

            int rowToReselect = -1;
            for (int i = 0; i < rooms.size(); i++) {
                RoomInfo room = rooms.get(i);
                if (room.roomId != null && room.roomId.equals(selectedRoomId)) {
                    rowToReselect = i;
                }
                String status = room.inGame ? "게임 중" : "대기 중";
                Object[] row = {
                        room.roomName,
                        room.currentPlayers + "/" + room.maxPlayers,
                        status
                };
                tableModel.addRow(row);
            }

            if (rooms.isEmpty()) {
                tableModel.addRow(new Object[]{"방이 없습니다", "-", "-"});
                joinRoomButton.setEnabled(false);
            } else {
                joinRoomButton.setEnabled(true);
                if (rowToReselect != -1) {
                    roomTable.setRowSelectionInterval(rowToReselect, rowToReselect);
                }
            }
        }

        public static class RoomInfo {
            public String roomId;
            public String roomName;
            public int currentPlayers;
            public int maxPlayers;
            public boolean inGame;

            public RoomInfo(String roomId, String roomName, int currentPlayers, int maxPlayers, boolean inGame) {
                this.roomId = roomId;
                this.roomName = roomName;
                this.currentPlayers = currentPlayers;
                this.maxPlayers = maxPlayers;
                this.inGame = inGame;
            }
        }
    }
}
