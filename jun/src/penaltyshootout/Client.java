
package penaltyshootout;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

public class Client extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final int PORT = 5001;

    // 화면 색상
    private final Color BG = new Color(24, 27, 34);
    private final Color PANEL = new Color(35, 41, 52);
    private final Color BLUE = new Color(79, 151, 222);
    private final Color TITLE = new Color(155, 190, 230);

    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private String nickname;
    private int roomId = -1;

    private JTextArea chatArea;
    private JTextField inputField;
    private DefaultListModel<RoomItem> roomModel;
    private JList<RoomItem> roomList;
    private JLabel statusLabel;
    private JLabel userLabel;
    private JButton joinButton;
    private JButton leaveButton;

    public Client() {
        createNicknameGUI();

        setTitle("WINNING GOAL");
        setSize(600, 360);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                closeChat();
            }
        });

        setVisible(true);
    }

    // 공통 버튼 디자인
    private JButton button(String text) {
        JButton b = new JButton(text);
        b.setFont(new Font("맑은 고딕", Font.BOLD, 14));
        b.setBackground(BLUE);
        b.setForeground(Color.WHITE);
        b.setOpaque(true);
        b.setContentAreaFilled(true);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        return b;
    }

    // 닉네임 입력 화면

    // 닉네임 입력 화면
    private void createNicknameGUI() {
        JPanel panel = new JPanel();
        panel.setBackground(BG);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(35, 70, 40, 70));

        // 제목을 직접 그리는 패널
        JPanel titlePanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);

                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(
                    RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON
                );

                g2.setColor(TITLE);
                g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 28));

                String text = "WINNING GOAL";
                FontMetrics fm = g2.getFontMetrics();

                int x = (getWidth() - fm.stringWidth(text)) / 2;
                int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();

                g2.drawString(text, x, y);
                g2.dispose();
            }
        };

        titlePanel.setBackground(BG);
        titlePanel.setOpaque(true);
        titlePanel.setMaximumSize(new Dimension(460, 45));
        titlePanel.setPreferredSize(new Dimension(460, 45));
        titlePanel.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel desc = new JLabel("⚽친구와 함께하는 온라인 승부차기");
        desc.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        desc.setForeground(Color.LIGHT_GRAY);
        desc.setAlignmentX(Component.CENTER_ALIGNMENT);

        JTextField nameField = new JTextField();
        nameField.setHorizontalAlignment(JTextField.CENTER);
        nameField.setMaximumSize(new Dimension(380, 45));

        JButton enter = button("입장하기");
        enter.setMaximumSize(new Dimension(225, 50));
        enter.setAlignmentX(Component.CENTER_ALIGNMENT);

        panel.add(titlePanel);
        panel.add(Box.createVerticalStrut(15));
        panel.add(desc);
        panel.add(Box.createVerticalStrut(30));
        panel.add(nameField);
        panel.add(Box.createVerticalStrut(20));
        panel.add(enter);

        enter.addActionListener(e -> enterGame(nameField));
        nameField.addActionListener(e -> enterGame(nameField));

        setContentPane(panel);
    }


    // 서버 접속 및 닉네임 등록
    private void enterGame(JTextField field) {
        nickname = field.getText().trim();

        if (nickname.isEmpty()) {
            JOptionPane.showMessageDialog(this, "닉네임을 입력해주세요.");
            return;
        }

        try {
            socket = new Socket("localhost", PORT);
            out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
            in = new BufferedReader(new InputStreamReader(
                    socket.getInputStream(), StandardCharsets.UTF_8));

            out.println(Protocol.NICK + "|" + nickname);
            String response = in.readLine();

            if (response == null) throw new Exception("서버 응답이 없습니다.");

            if (response.startsWith(Protocol.ERROR + "|")) {
                JOptionPane.showMessageDialog(this, response.split("\\|", 2)[1]);
                closeConnection();
                return;
            }

            if (response.startsWith(Protocol.OK + "|")) {
                createLobbyGUI();
                receiveMessages();
            } else {
                throw new Exception("서버 응답 오류");
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                    "서버에 연결할 수 없습니다.\n" + e.getMessage());
            closeConnection();
        }
    }

    // 대기실 화면
    private void createLobbyGUI() {
        setTitle("WINNING GOAL - 대기실");
        setSize(900, 600);
        setMinimumSize(new Dimension(750, 500));
        setLocationRelativeTo(null);

        JPanel main = new JPanel(new BorderLayout(12, 12));
        main.setBackground(BG);
        main.setBorder(BorderFactory.createEmptyBorder(20, 25, 20, 25));

        // 상단 제목과 접속자 수
        JPanel header = new JPanel(new GridLayout(3, 1));
        header.setBackground(BG);

        JLabel title = new JLabel("⚽ WINNING GOAL", SwingConstants.CENTER);
        title.setFont(new Font("맑은 고딕", Font.BOLD, 27));
        title.setForeground(TITLE);

        JLabel welcome = new JLabel("환영합니다, " + nickname + "님!",
                SwingConstants.CENTER);
        welcome.setForeground(Color.WHITE);

        userLabel = new JLabel("접속자: 1명", SwingConstants.CENTER);
        userLabel.setForeground(Color.LIGHT_GRAY);

        header.add(title);
        header.add(welcome);
        header.add(userLabel);
        main.add(header, BorderLayout.NORTH);

        // 왼쪽 방 목록
        JPanel rooms = new JPanel(new BorderLayout(8, 8));
        rooms.setBackground(PANEL);
        rooms.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JLabel roomTitle = new JLabel("방 목록");
        roomTitle.setForeground(TITLE);
        roomTitle.setFont(new Font("맑은 고딕", Font.BOLD, 18));

        roomModel = new DefaultListModel<>();
        roomList = new JList<>(roomModel);
        roomList.setFont(new Font("맑은 고딕", Font.PLAIN, 14));
        roomList.setBackground(new Color(45, 52, 64));
        roomList.setForeground(Color.WHITE);
        roomList.setSelectionBackground(BLUE);
        roomList.setFixedCellHeight(60);

        JPanel roomButtons = new JPanel(new GridLayout(1, 2, 8, 0));
        roomButtons.setBackground(PANEL);

        JButton createButton = button("방 만들기");
        joinButton = button("방 참가");

        roomButtons.add(createButton);
        roomButtons.add(joinButton);

        rooms.add(roomTitle, BorderLayout.NORTH);
        rooms.add(new JScrollPane(roomList), BorderLayout.CENTER);
        rooms.add(roomButtons, BorderLayout.SOUTH);

        // 오른쪽 채팅 화면
        JPanel chat = new JPanel(new BorderLayout(8, 8));
        chat.setBackground(PANEL);
        chat.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JLabel chatTitle = new JLabel("대기실 채팅");
        chatTitle.setForeground(TITLE);
        chatTitle.setFont(new Font("맑은 고딕", Font.BOLD, 18));

        chatArea = new JTextArea();
        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setFont(new Font("맑은 고딕", Font.PLAIN, 14));
        chatArea.setBackground(new Color(45, 52, 64));
        chatArea.setForeground(Color.WHITE);

        inputField = new JTextField();
        JButton sendButton = button("전송");

        JPanel input = new JPanel(new BorderLayout(5, 5));
        input.setBackground(PANEL);
        input.add(inputField, BorderLayout.CENTER);
        input.add(sendButton, BorderLayout.EAST);

        chat.add(chatTitle, BorderLayout.NORTH);
        chat.add(new JScrollPane(chatArea), BorderLayout.CENTER);
        chat.add(input, BorderLayout.SOUTH);

        JPanel center = new JPanel(new GridLayout(1, 2, 12, 0));
        center.setBackground(BG);
        center.add(rooms);
        center.add(chat);
        main.add(center, BorderLayout.CENTER);

        // 하단 방 상태와 나가기 버튼
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBackground(BG);

        statusLabel = new JLabel("현재 상태: 대기실");
        statusLabel.setForeground(Color.WHITE);

        leaveButton = button("방 나가기");
        leaveButton.setEnabled(false);

        bottom.add(statusLabel, BorderLayout.WEST);
        bottom.add(leaveButton, BorderLayout.EAST);
        main.add(bottom, BorderLayout.SOUTH);

        // 버튼 이벤트 연결
        createButton.addActionListener(e -> showCreateDialog());
        joinButton.addActionListener(e -> joinRoom());
        leaveButton.addActionListener(e -> out.println(Protocol.LEAVE));
        sendButton.addActionListener(e -> sendMessage());
        inputField.addActionListener(e -> sendMessage());

        setContentPane(main);
        revalidate();
        repaint();
    }

    // 방 생성 창
    private void showCreateDialog() {
        JTextField name = new JTextField();
        JComboBox<String> capacity = new JComboBox<>(
                new String[]{"2명", "4명", "8명"});

        JPanel panel = new JPanel(new GridLayout(0, 1, 5, 5));
        panel.add(new JLabel("방 이름"));
        panel.add(name);
        panel.add(new JLabel("최대 인원"));
        panel.add(capacity);

        int result = JOptionPane.showConfirmDialog(
                this, panel, "방 만들기", JOptionPane.OK_CANCEL_OPTION);

        if (result != JOptionPane.OK_OPTION) return;

        String roomName = name.getText().trim();

        if (roomName.isEmpty() || roomName.contains("|")
                || roomName.contains(",") || roomName.contains(";")) {
            JOptionPane.showMessageDialog(this,
                    "방 이름을 입력해주세요. | , ; 문자는 사용할 수 없습니다.");
            return;
        }

        int max = Integer.parseInt(
                ((String) capacity.getSelectedItem()).replace("명", ""));

        out.println(Protocol.CREATE + "|" + roomName + "|" + max);
    }

    // 선택한 방에 참가
    private void joinRoom() {
        RoomItem selected = roomList.getSelectedValue();

        if (selected == null) {
            JOptionPane.showMessageDialog(this, "참가할 방을 선택해주세요.");
        } else if (roomId == -1) {
            out.println(Protocol.JOIN + "|" + selected.id);
        }
    }

    // 채팅 메시지 전송
    private void sendMessage() {
        String message = inputField.getText().trim();
        if (message.isEmpty()) return;

        if (message.equals("/quit")) {
            closeChat();
            return;
        }

        String command = roomId == -1 ? Protocol.CHAT : Protocol.ROOM_CHAT;
        out.println(command + "|" + message);
        inputField.setText("");
    }

    // 서버 메시지를 별도 스레드에서 수신
    private void receiveMessages() {
        Thread receiver = new Thread(() -> {
            try {
                String message;
                while ((message = in.readLine()) != null) {
                    final String received = message;
                    SwingUtilities.invokeLater(() -> processMessage(received));
                }
            } catch (IOException e) {
                SwingUtilities.invokeLater(() ->
                        appendChat("서버 연결이 종료되었습니다."));
            }
        });

        receiver.setDaemon(true);
        receiver.start();
    }

    // 서버 명령에 따라 화면 갱신
    private void processMessage(String message) {
        String[] p = message.split("\\|", 3);
        String command = p[0];

        switch (command) {
            case Protocol.USER_LIST:
                int count = p.length > 1 && !p[1].isEmpty()
                        ? p[1].split(",").length : 0;
                userLabel.setText("접속자: " + count + "명");
                break;

            case Protocol.ROOM_LIST:
                roomModel.clear();

                if (p.length > 1 && !p[1].isEmpty()) {
                    for (String data : p[1].split(";")) {
                        String[] r = data.split(",", 5);

                        if (r.length == 5) {
                            try {
                                roomModel.addElement(new RoomItem(
                                        Integer.parseInt(r[0]), r[1],
                                        Integer.parseInt(r[2]),
                                        Integer.parseInt(r[3]), r[4]));
                            } catch (NumberFormatException ignored) {}
                        }
                    }
                }
                break;

            case Protocol.CHAT:
            case Protocol.ROOM_CHAT:
                if (p.length == 3) appendChat("[" + p[1] + "] " + p[2]);
                break;

            case Protocol.ROOM_ENTER:
                if (p.length == 3) {
                    roomId = Integer.parseInt(p[1]);
                    statusLabel.setText("현재 방: " + p[2]);
                    leaveButton.setEnabled(true);
                    joinButton.setEnabled(false);
                    appendChat(p[2] + " 방에 입장했습니다.");
                }
                break;

            case Protocol.ROOM_LEFT:
                roomId = -1;
                statusLabel.setText("현재 상태: 대기실");
                leaveButton.setEnabled(false);
                joinButton.setEnabled(true);
                appendChat("방에서 나왔습니다.");
                break;

            case Protocol.ROOM_USERS:
                if (p.length > 1) appendChat("방 참가자: " + p[1]);
                break;

            case Protocol.ERROR:
                JOptionPane.showMessageDialog(this,
                        p.length > 1 ? p[1] : "오류가 발생했습니다.");
                break;
        }
    }

    // 채팅창에 메시지 출력
    private void appendChat(String message) {
        if (chatArea == null) return;
        chatArea.append(message + "\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }

    // 서버 연결 종료
    private void closeConnection() {
        try {
            if (out != null) out.println(Protocol.QUIT);
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException ignored) {}
    }

    private void closeChat() {
        closeConnection();
        dispose();
    }

    // 방 목록에 표시할 정보
    private static class RoomItem {
        int id, count, max;
        String name, host;

        RoomItem(int id, String name, int count, int max, String host) {
            this.id = id;
            this.name = name;
            this.count = count;
            this.max = max;
            this.host = host;
        }

        public String toString() {
            return "<html><b>" + name + "</b><br>방장: " + host
                    + " &nbsp; 인원: " + count + "/" + max + "</html>";
        }
    }

    public static void main(String[] args) {
        // macOS 기본 테마 대신 Swing 기본 테마 사용
        try {
            UIManager.setLookAndFeel(
                    UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception e) {
            e.printStackTrace();
        }

        SwingUtilities.invokeLater(Client::new);
    }
}








