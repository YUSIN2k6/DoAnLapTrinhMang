package com.vku.lanmonitor.student.ui;

import com.vku.lanmonitor.student.net.StudentTcpClient;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.io.File;

public class LoginFrame extends JFrame {
    private static Process clientAgentProcess;
    private static boolean shutdownHookRegistered = false;

    private JTextField txtStudentId;
    private JPasswordField txtPassword;
    private JTextField txtServerIp;
    private JButton btnLogin;
    private JLabel lblStatus;

    private StudentTcpClient tcpClient;
    private String lastConnectedHost = "";
    private final int serverPort = 9999;

    public LoginFrame() {
        registerAgentShutdownHook();
        initComponents();
    }

    private static synchronized void registerAgentShutdownHook() {
        if (!shutdownHookRegistered) {
            shutdownHookRegistered = true;
            Runtime.getRuntime().addShutdownHook(new Thread(LoginFrame::stopLanClientBackground));
        }
    }

    public static synchronized void stopLanClientBackground() {
        if (clientAgentProcess != null && clientAgentProcess.isAlive()) {
            clientAgentProcess.destroy();
            clientAgentProcess = null;
        }
    }

    private void initComponents() {
        setTitle("Đăng nhập - LAN Monitor");
        setSize(480, 520);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setResizable(false);

        tcpClient = new StudentTcpClient();
        tcpClient.setMessageListener(this::handleServerMessage);

        JPanel wrapper = new JPanel(new GridBagLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                GradientPaint gp = new GradientPaint(
                        0, 0, StudentTheme.DARK_NAVY,
                        getWidth(), getHeight(), new Color(0x1E, 0x3A, 0x5F));
                g2.setPaint(gp);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };

        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(StudentTheme.ACCENT_SKY, 2, true),
                new EmptyBorder(28, 34, 26, 34)));
        card.setPreferredSize(new Dimension(410, 445));

        JLabel lblTitle = new JLabel("THI TRẮC NGHIỆM LAN");
        lblTitle.setFont(StudentTheme.FONT_TITLE);
        lblTitle.setForeground(StudentTheme.PRIMARY_BLUE);
        lblTitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel lblSub = new JLabel("Đăng nhập thông tin thí sinh để vào phòng chờ");
        lblSub.setFont(StudentTheme.FONT_SMALL);
        lblSub.setForeground(StudentTheme.TEXT_MUTED);
        lblSub.setAlignmentX(Component.CENTER_ALIGNMENT);

        card.add(lblTitle);
        card.add(Box.createVerticalStrut(4));
        card.add(lblSub);
        card.add(Box.createVerticalStrut(22));

        txtStudentId = createStyledField("");
        card.add(createFieldBlock("Mã số sinh viên:", txtStudentId));
        card.add(Box.createVerticalStrut(14));

        txtPassword = new JPasswordField("123456", 20);
        styleInput(txtPassword);
        card.add(createFieldBlock("Mật khẩu phòng thi:", txtPassword));
        card.add(Box.createVerticalStrut(14));

        txtServerIp = createStyledField("localhost");
        card.add(createFieldBlock("Địa chỉ IP Máy chủ (Server):", txtServerIp));
        card.add(Box.createVerticalStrut(22));

        btnLogin = StudentTheme.createPrimaryButton("ĐĂNG NHẬP VÀO PHÒNG THI", StudentTheme.PRIMARY_BLUE);
        btnLogin.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnLogin.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        btnLogin.addActionListener(e -> handleLogin());
        card.add(btnLogin);
        card.add(Box.createVerticalStrut(12));

        lblStatus = new JLabel(" ");
        lblStatus.setFont(StudentTheme.FONT_SMALL.deriveFont(Font.BOLD));
        lblStatus.setForeground(StudentTheme.TEXT_MUTED);
        lblStatus.setAlignmentX(Component.CENTER_ALIGNMENT);
        card.add(lblStatus);

        wrapper.add(card);
        setContentPane(wrapper);

        txtStudentId.addActionListener(e -> txtPassword.requestFocus());
        txtPassword.addActionListener(e -> txtServerIp.requestFocus());
        txtServerIp.addActionListener(e -> handleLogin());
    }

    private JTextField createStyledField(String defaultValue) {
        JTextField field = new JTextField(defaultValue, 20);
        styleInput(field);
        return field;
    }

    private void styleInput(JTextField field) {
        field.setFont(StudentTheme.FONT_BASE);
        field.setForeground(StudentTheme.TEXT_DARK);
        field.setBackground(new Color(0xF8, 0xFA, 0xFC));
        field.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(StudentTheme.BORDER_LIGHT, 1, true),
                new EmptyBorder(7, 10, 7, 10)));
    }

    private JPanel createFieldBlock(String labelText, JComponent input) {
        JPanel panel = new JPanel(new BorderLayout(4, 5));
        panel.setOpaque(false);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        JLabel lbl = new JLabel(labelText);
        lbl.setFont(StudentTheme.FONT_BOLD);
        lbl.setForeground(StudentTheme.TEXT_DARK);
        panel.add(lbl, BorderLayout.NORTH);
        panel.add(input, BorderLayout.CENTER);
        return panel;
    }

    private void handleLogin() {
        String studentId = txtStudentId.getText().trim();
        String password = new String(txtPassword.getPassword());
        String host = txtServerIp.getText().trim();

        if (studentId.isEmpty()) {
            showStatus("Vui lòng nhập mã số sinh viên!", StudentTheme.RED);
            txtStudentId.requestFocus();
            return;
        }
        if (password.isEmpty()) {
            showStatus("Vui lòng nhập mật khẩu!", StudentTheme.RED);
            txtPassword.requestFocus();
            return;
        }
        if (host.isEmpty()) {
            showStatus("Vui lòng nhập địa chỉ IP Server!", StudentTheme.RED);
            txtServerIp.requestFocus();
            return;
        }

        btnLogin.setEnabled(false);
        showStatus("Đang kết nối tới máy chủ...", StudentTheme.PRIMARY_BLUE);

        new Thread(() -> {
            try {
                if (!tcpClient.isConnected() || !host.equals(lastConnectedHost)) {
                    tcpClient.setMessageListener(this::handleServerMessage);
                    tcpClient.connect(host, serverPort);
                    lastConnectedHost = host;
                    Thread.sleep(200);
                }
                tcpClient.sendCommand("STUDENT_LOGIN:" + studentId + ":" + password);
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    showStatus("Không thể kết nối máy chủ (" + host + ":" + serverPort + ")", StudentTheme.RED);
                    btnLogin.setEnabled(true);
                });
            }
        }, "StudentLoginThread").start();
    }

    private void handleServerMessage(String message) {
        SwingUtilities.invokeLater(() -> {
            if (message.startsWith("LOGIN_OK")) {
                String studentId = txtStudentId.getText().trim();
                String host = txtServerIp.getText().trim();
                showStatus("Đăng nhập thành công!", StudentTheme.GREEN);
                startLanClientBackground(host, studentId);
                openStudentHome(studentId);
            } else if (message.startsWith("LOGIN_FAIL")) {
                showStatus("Sai thông tin đăng nhập hoặc mật khẩu!", StudentTheme.RED);
                btnLogin.setEnabled(true);
            } else if (message.startsWith("ERROR:")) {
                showStatus(message.substring(6), StudentTheme.RED);
                btnLogin.setEnabled(true);
            }
        });
    }

    private static String resolveJavawExecutable() {
        String javaHome = System.getProperty("java.home");
        if (javaHome != null && !javaHome.isEmpty()) {
            File javaw = new File(javaHome, "bin\\javaw.exe");
            if (javaw.exists()) {
                return javaw.getAbsolutePath();
            }
        }
        return "javaw";
    }

    private synchronized void startLanClientBackground(String ip, String studentId) {
        try {
            stopLanClientBackground();

            File clientJar = new File("lan-client/target/lan-client-1.0.0-jar-with-dependencies.jar");
            if (!clientJar.exists()) {
                clientJar = new File("../lan-client/target/lan-client-1.0.0-jar-with-dependencies.jar");
            }
            if (!clientJar.exists()) {
                return;
            }

            ProcessBuilder pb = new ProcessBuilder(
                    resolveJavawExecutable(),
                    "-Dfile.encoding=UTF-8",
                    "-jar",
                    clientJar.getAbsolutePath(),
                    ip,
                    studentId);
            clientAgentProcess = pb.start();
        } catch (Exception ignored) {
        }
    }

    private void openStudentHome(String studentId) {
        SwingUtilities.invokeLater(() -> {
            new StudentHomeFrame(studentId, tcpClient);
            dispose();
        });
    }

    private void showStatus(String message, Color color) {
        lblStatus.setText(message);
        lblStatus.setForeground(color);
    }
}
