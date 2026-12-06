package Client;

import Client.LobbyClient;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.InetAddress;
import java.net.UnknownHostException;

public class ClientMain extends JFrame {

    public static final int PORT = 3000;

	InetAddress inetAddress = null;

	private JTextField t_UserName;
    private JTextField t_IpAddress;
    private JTextField t_PortNumber;
    private JPanel mainPanel = new JPanel();

    public ClientMain() {
        setTitle("Winning GOAL");
        setSize(520, 500);
        setLocationRelativeTo(null); // 화면 중앙에 프레임 띄우기
        buildGUI();
        setVisible(true);
        setResizable(false);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
    }

    private void buildGUI() {

        mainPanel.setBackground(new Color(24, 27, 34));
        mainPanel.setBorder(new EmptyBorder(5, 5, 5, 5));
        mainPanel.setLayout(null); // 절대 위치 레이아웃 사용

        JLabel l_Title = new JLabel("Winning GOAL");
        l_Title.setFont(new Font("Comic Sans MS", Font.BOLD, 40));
        l_Title.setForeground(new Color(155, 190, 230));

        // JLabel의 크기를 텍스트에 맞게 조절
        l_Title.setSize(400, 60);
        //l_Title.setSize(l_Title.getPreferredSize());
        l_Title.setLocation(105, 30); // 제목 위치 조정

        JLabel l_Subtitle = new JLabel("⚽친구와 함께하는 승부차기");

        l_Subtitle.setFont(new Font("SANS_SERIF", Font.BOLD, 20));
        l_Subtitle.setForeground(Color.WHITE);

        l_Subtitle.setSize(400, 60);
        l_Subtitle.setLocation(125, 70);

        mainPanel.add(l_Title);
        mainPanel.add(l_Subtitle);

        // 축구공 아이콘 추가
        ImageIcon ballIcon = new ImageIcon("images/soccerball.png");
        Image ballImage = ballIcon.getImage(); // ImageIcon을 Image로 변환
        Image scaledBallImage = ballImage.getScaledInstance(50, 50, Image.SCALE_SMOOTH); // 이미지 크기 조절
        ImageIcon scaledPencilIcon = new ImageIcon(scaledBallImage); // 다시 ImageIcon으로 변환
        JLabel l_ball = new JLabel(scaledPencilIcon);
        l_ball.setBounds(25, 35, 50, 50); // 아이콘 위치 및 크기 조정
        mainPanel.add(l_ball);

        JLabel l_UserName = new JLabel("사용자 이름");
        l_UserName.setFont(new Font("Malgun Gothic", Font.PLAIN, 16));
        l_UserName.setForeground(Color.WHITE);

        l_UserName.setBounds(123, 139, 102, 33);
        mainPanel.add(l_UserName);

        t_UserName = new JTextField();
        t_UserName.setFont(new Font("Malgun Gothic", Font.BOLD, 14));
        t_UserName.setBackground(new Color(35, 41, 52));
        t_UserName.setForeground(Color.WHITE);
        t_UserName.setCaretColor(Color.WHITE);
        t_UserName.setHorizontalAlignment(SwingConstants.CENTER);
        t_UserName.setBounds(254, 139, 116, 33);
        mainPanel.add(t_UserName);
        t_UserName.setColumns(10);

        JLabel lblIpAddress = new JLabel("IP Address");
        lblIpAddress.setFont(new Font("Malgun Gothic", Font.PLAIN, 16));
        lblIpAddress.setForeground(Color.WHITE);
        lblIpAddress.setBounds(123, 213, 102, 33);
        mainPanel.add(lblIpAddress);

        t_IpAddress = new JTextField();
        t_IpAddress.setFont(new Font("Malgun Gothic", Font.BOLD, 14));
        t_IpAddress.setBackground(new Color(35, 41, 52));
        t_IpAddress.setForeground(Color.WHITE);
        t_IpAddress.setCaretColor(Color.WHITE);
        t_IpAddress.setHorizontalAlignment(SwingConstants.CENTER);
        t_IpAddress.setText("127.0.0.1");
        t_IpAddress.setColumns(10);
        t_IpAddress.setBounds(254, 213, 116, 33);
        mainPanel.add(t_IpAddress);

        try {
            inetAddress = InetAddress.getLocalHost();
            t_IpAddress.setText(inetAddress.getHostAddress());
        } catch (UnknownHostException e) {
            throw new RuntimeException(e);
        }

        JLabel lblPortNumber = new JLabel("Port Number");
        lblPortNumber.setFont(new Font("Malgun Gothic", Font.PLAIN, 16));
        lblPortNumber.setForeground(Color.WHITE);
        lblPortNumber.setBounds(123, 292, 102, 33);
        mainPanel.add(lblPortNumber);

        t_PortNumber = new JTextField();
        t_PortNumber.setFont(new Font("Malgun Gothic", Font.BOLD, 14));
        t_PortNumber.setBackground(new Color(35, 41, 52));
        t_PortNumber.setForeground(Color.WHITE);
        t_PortNumber.setText("3000");
        t_PortNumber.setHorizontalAlignment(SwingConstants.CENTER);
        t_PortNumber.setColumns(10);
        t_PortNumber.setBounds(254, 292, 116, 33);
        t_PortNumber.setEditable(false); // 포트번호 수정 불가
        mainPanel.add(t_PortNumber);

        JButton startButton = new JButton("입장하기");
        startButton.setFont(new Font("Malgun Gothic", Font.BOLD, 20));

        startButton.setBackground(new Color(79, 151, 222));
        startButton.setForeground(Color.WHITE);
        startButton.setOpaque(true);

        startButton.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.lightGray, 3), // 회색 외곽선
                BorderFactory.createEmptyBorder(5, 10, 5, 10) // 내부 여백
        ));


        startButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                startButton.setBackground(new Color(95, 165, 235));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                startButton.setBackground(new Color(79, 151, 222));
            }
        });

        startButton.setBounds(166, 375, 162, 48);

        startButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String userName = t_UserName.getText().trim();
                String ipAddress = t_IpAddress.getText().trim();
                String portNumber = t_PortNumber.getText().trim();
                startGame(userName, ipAddress, Integer.parseInt(portNumber));
            }
        });
        mainPanel.add(startButton);

        setContentPane(mainPanel);
    }

    private void startGame(String userName, String ipAddress, int portNumber) {
        dispose(); // 현재 창 닫기
        LobbyClient lobbyClient = new LobbyClient(userName, ipAddress, portNumber);
    }

    public static void main(String[] args) {
        ClientMain frame = new ClientMain();
    }
}
