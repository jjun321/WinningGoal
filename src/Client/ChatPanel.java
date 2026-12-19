package Client;

import javax.swing.*;
import java.awt.*;
import java.util.function.Consumer;

public class ChatPanel extends JPanel {
    private final JTextArea chatArea;
    private final JTextField chatInput;
    private Consumer<String> networkSender;

    public ChatPanel(Consumer<String> networkSender) {
        this.networkSender = networkSender != null ? networkSender : message -> { };
        setLayout(new BorderLayout(0, 10));
        setBackground(new Color(18, 20, 24));
        setPreferredSize(new Dimension(200, 580));
        setBorder(BorderFactory.createCompoundBorder(
                new javax.swing.border.LineBorder(new Color(70, 75, 85), 1, true),
                BorderFactory.createEmptyBorder(15, 12, 12, 12)
        ));

        chatArea = new JTextArea();
        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setBackground(new Color(18, 20, 24));
        chatArea.setForeground(new Color(220, 225, 235));
        chatArea.setFont(new Font("맑은 고딕", Font.PLAIN, 14));

        chatInput = new JTextField();
        chatInput.setBackground(new Color(30, 34, 42));
        chatInput.setForeground(Color.WHITE);
        chatInput.setCaretColor(Color.WHITE);
        chatInput.setFont(new Font("맑은 고딕", Font.PLAIN, 14));
        chatInput.setBorder(BorderFactory.createCompoundBorder(
                new javax.swing.border.LineBorder(new Color(70, 75, 85), 1, true),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)
        ));

        JButton sendButton = new JButton("전송");
        sendButton.setBackground(new Color(95, 155, 220));
        sendButton.setForeground(new Color(20, 25, 35));
        sendButton.setFont(new Font("맑은 고딕", Font.BOLD, 14));
        sendButton.setFocusPainted(false);
        sendButton.addActionListener(event -> sendMessage());
        chatInput.addActionListener(event -> sendMessage());

        JPanel inputPanel = new JPanel(new BorderLayout(8, 0));
        inputPanel.setOpaque(false);
        inputPanel.add(chatInput, BorderLayout.CENTER);
        inputPanel.add(sendButton, BorderLayout.EAST);

        add(new JScrollPane(chatArea), BorderLayout.CENTER);
        add(inputPanel, BorderLayout.SOUTH);
    }

    public void setNetworkSender(Consumer<String> networkSender) {
        this.networkSender = networkSender != null ? networkSender : message -> { };
    }

    private void sendMessage() {
        String message = chatInput.getText().trim();
        if (!message.isEmpty()) {
            networkSender.accept("CHAT|" + message);
            chatInput.setText("");

            // 채팅 전송 후 키보드 포커스를 게임 화면으로 이동
            JRootPane root = SwingUtilities.getRootPane(this);
            if (root != null &&
                SwingUtilities.getWindowAncestor(this) instanceof GameFieldRoom) {
                root.setFocusable(true);
                SwingUtilities.invokeLater(() -> root.requestFocusInWindow());
            }
        }
    }

    public void appendChat(String message) {
        chatArea.append(message + "\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
    }

    public void handleServerMessage(String message) {
        String[] parts = message.split("\\|", 3);
        if (parts.length == 3 && "CHAT".equals(parts[0])) {
            appendChat("[" + parts[1] + "] " + parts[2]);
        }
    }
}
