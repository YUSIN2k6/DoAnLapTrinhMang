package com.vku.lanmonitor.admin.ui;

import com.vku.lanmonitor.admin.net.AdminTcpClient;
import com.vku.lanmonitor.admin.service.ProcessManager;
import com.vku.lanmonitor.admin.ui.theme.LanMonitorTheme;

import javax.swing.*;
import java.awt.*; // includes GraphicsEnvironment and Rectangle
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * Admin Login Frame with integrated Server control and real-time status check.
 * UI Theme: Dragon Ball Z — Son Goku Power Palette.
 */
public class AdminLoginFrame extends JFrame {
    private JTextField txtUsername;
    private JPasswordField txtPassword;
    private JComboBox<String> cmbServerHost;
    private JTextField txtServerPort;
    private JButton btnLogin;
    private JButton btnStartServer;
    private JLabel lblStatus;
    private JLabel serverStatusLabel;
    private AdminTcpClient tcpClient;
    private final ProcessManager processManager;
    private javax.swing.Timer statusCheckTimer;
    private volatile boolean serverOnline = false;

    public AdminLoginFrame() {
        this.processManager = new ProcessManager();
        initComponents();
        initServerStatusCheck();
    }

    private void initComponents() {
        setTitle("Đăng nhập Giám thị - LAN Monitor");
        setSize(450, 490);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(true);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                GraphicsEnvironment env = GraphicsEnvironment.getLocalGraphicsEnvironment();
                Rectangle bounds = env.getMaximumWindowBounds();
                setMaximizedBounds(bounds);
                setExtendedState(getExtendedState() | JFrame.MAXIMIZED_BOTH);
            }

            @Override
            public void windowClosing(WindowEvent e) {
                if (statusCheckTimer != null) {
                    statusCheckTimer.stop();
                }
                if (tcpClient != null) {
                    tcpClient.disconnect();
                }
                processManager.stopAll();
                dispose();
                System.exit(0);
            }
        });

        // ============================================================
        // GOKU THEME — Card bọc form (viền vàng Super Saiyan Gold)
        // ============================================================
        JPanel mainPanel = new JPanel();
        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
        mainPanel.setOpaque(false);
        mainPanel.setMaximumSize(new Dimension(420, 580));

        // Card viền vàng bọc form
        JPanel cardPanel = new JPanel();
        cardPanel.setLayout(new BoxLayout(cardPanel, BoxLayout.Y_AXIS));
        cardPanel.setBackground(LanMonitorTheme.DARK_CARD);
        cardPanel.setBorder(BorderFactory.createCompoundBorder(
                new javax.swing.border.LineBorder(LanMonitorTheme.DARK_BORDER, 2),
                BorderFactory.createEmptyBorder(24, 32, 24, 32)));
        cardPanel.setMaximumSize(new Dimension(420, 580));

        // ---- Logo / Tiêu đề — Power Level style ----
        JLabel lblTitle = new JLabel("LAN MONITOR", SwingConstants.CENTER);
        lblTitle.setFont(LanMonitorTheme.FONT_GIANT);
        lblTitle.setForeground(LanMonitorTheme.PURPLE_HEADER); // Cam Goku
        lblTitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel lblSub = new JLabel("CONTROL CENTER - ADMIN POWER", SwingConstants.CENTER);
        lblSub.setFont(LanMonitorTheme.FONT_SMALL);
        lblSub.setForeground(LanMonitorTheme.TEXT_MUTED);
        lblSub.setAlignmentX(Component.CENTER_ALIGNMENT);

        cardPanel.add(Box.createVerticalStrut(10));
        cardPanel.add(lblTitle);
        cardPanel.add(lblSub);
        cardPanel.add(Box.createVerticalStrut(16));

        // ---- Server Status Panel ----
        JPanel serverStatusPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 0));
        serverStatusPanel.setOpaque(false);
        serverStatusPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        serverStatusLabel = new JLabel("Server: OFFLINE");
        serverStatusLabel.setFont(LanMonitorTheme.FONT_BOLD);
        serverStatusLabel.setForeground(LanMonitorTheme.RED_BTN);
        serverStatusPanel.add(serverStatusLabel);
        cardPanel.add(serverStatusPanel);
        cardPanel.add(Box.createVerticalStrut(10));

        // ---- Start / Stop Server Toggle Button ----
        btnStartServer = new JButton("KHỞI ĐỘNG SERVER") {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg;
                if (!isEnabled()) {
                    bg = new Color(0x47, 0x55, 0x69);
                } else if (serverOnline) {
                    bg = getModel().isRollover() ? LanMonitorTheme.RED_BTN.brighter() : LanMonitorTheme.RED_BTN;
                } else {
                    bg = getModel().isRollover() ? LanMonitorTheme.GREEN_BTN.brighter() : LanMonitorTheme.GREEN_BTN;
                }
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btnStartServer.setFont(LanMonitorTheme.FONT_BOLD);
        btnStartServer.setForeground(Color.WHITE);
        btnStartServer.setFocusPainted(false);
        btnStartServer.setBorderPainted(false);
        btnStartServer.setContentAreaFilled(false);
        btnStartServer.setOpaque(false);
        btnStartServer.setBorder(BorderFactory.createEmptyBorder(7, 16, 7, 16));
        btnStartServer.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnStartServer.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnStartServer.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        btnStartServer.addActionListener(e -> toggleServerFromLogin());
        cardPanel.add(btnStartServer);
        cardPanel.add(Box.createVerticalStrut(16));

        // ---- Username ----
        JPanel panelUser = new JPanel(new BorderLayout(5, 3));
        panelUser.setOpaque(false);
        JLabel lblUser = new JLabel("T\u00E0i kho\u1EA3n:");
        lblUser.setFont(LanMonitorTheme.FONT_BOLD);
        lblUser.setForeground(LanMonitorTheme.DARK_BORDER);
        panelUser.add(lblUser, BorderLayout.NORTH);
        txtUsername = new JTextField("admin", 20);
        styleKiField(txtUsername);
        panelUser.add(txtUsername, BorderLayout.CENTER);
        cardPanel.add(panelUser);
        cardPanel.add(Box.createVerticalStrut(10));

        // ---- Password ----
        JPanel panelPass = new JPanel(new BorderLayout(5, 3));
        panelPass.setOpaque(false);
        JLabel lblPass = new JLabel("M\u1EADt kh\u1EA9u:");
        lblPass.setFont(LanMonitorTheme.FONT_BOLD);
        lblPass.setForeground(LanMonitorTheme.DARK_BORDER);
        panelPass.add(lblPass, BorderLayout.NORTH);
        txtPassword = new JPasswordField("123456", 20);
        styleKiField(txtPassword);
        panelPass.add(txtPassword, BorderLayout.CENTER);
        cardPanel.add(panelPass);
        cardPanel.add(Box.createVerticalStrut(10));

        // ---- Server Host (ComboBox tự động dò IP máy, ưu tiên Wi-Fi) ----
        JPanel panelHost = new JPanel(new BorderLayout(5, 3));
        panelHost.setOpaque(false);
        JLabel lblHost = new JLabel("Server IP (Ưu tiên Wi-Fi):");
        lblHost.setFont(LanMonitorTheme.FONT_BOLD);
        lblHost.setForeground(LanMonitorTheme.DARK_BORDER);
        panelHost.add(lblHost, BorderLayout.NORTH);
        cmbServerHost = new JComboBox<>(detectLocalIpOptions());
        cmbServerHost.setEditable(true);
        styleKiComboBox(cmbServerHost);
        panelHost.add(cmbServerHost, BorderLayout.CENTER);
        cardPanel.add(panelHost);
        cardPanel.add(Box.createVerticalStrut(10));

        // ---- Server Port ----
        JPanel panelPort = new JPanel(new BorderLayout(5, 3));
        panelPort.setOpaque(false);
        JLabel lblPort = new JLabel("Server Port:");
        lblPort.setFont(LanMonitorTheme.FONT_BOLD);
        lblPort.setForeground(LanMonitorTheme.DARK_BORDER);
        panelPort.add(lblPort, BorderLayout.NORTH);
        txtServerPort = new JTextField("9999", 20);
        styleKiField(txtServerPort);
        panelPort.add(txtServerPort, BorderLayout.CENTER);
        cardPanel.add(panelPort);
        cardPanel.add(Box.createVerticalStrut(20));

        // ---- Button Login — Kamehameha Orange Gradient ----
        btnLogin = LanMonitorTheme.createKiButton(
                "ĐĂNG NHẬP",
                LanMonitorTheme.PURPLE_HEADER,
                new Color(0xEA, 0x58, 0x0C));
        btnLogin.setFont(LanMonitorTheme.FONT_BOLD.deriveFont(15f));
        btnLogin.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnLogin.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        btnLogin.addActionListener(e -> handleLogin());
        cardPanel.add(btnLogin);
        cardPanel.add(Box.createVerticalStrut(10));

        // ---- Button Register ----
        JButton btnRegister = LanMonitorTheme.createSecondaryButton("ĐĂNG KÝ TÀI KHOẢN", new Color(0x33, 0x41, 0x55));
        btnRegister.setFont(LanMonitorTheme.FONT_BOLD.deriveFont(13f));
        btnRegister.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnRegister.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        btnRegister.addActionListener(e -> openRegisterDialog());
        cardPanel.add(btnRegister);
        cardPanel.add(Box.createVerticalStrut(10));

        // ---- Status label ----
        lblStatus = new JLabel(" ");
        lblStatus.setFont(LanMonitorTheme.FONT_SMALL);
        lblStatus.setForeground(LanMonitorTheme.TEXT_MUTED);
        lblStatus.setAlignmentX(Component.CENTER_ALIGNMENT);
        cardPanel.add(lblStatus);

        mainPanel.add(cardPanel);

        // ============================================================
        // Wrapper với nền gradient tối Saiyan Arena
        // ============================================================
        JPanel wrapperPanel = new JPanel(new GridBagLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                GradientPaint gp = new GradientPaint(
                        0, 0, new Color(0x0F, 0x17, 0x2A),
                        getWidth(), getHeight(), new Color(0x1E, 0x3A, 0x5F));
                g2.setPaint(gp);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        wrapperPanel.setDoubleBuffered(true);
        wrapperPanel.add(mainPanel);
        add(wrapperPanel);

        // Enter key shortcuts
        txtUsername.addActionListener(e -> txtPassword.requestFocus());
        txtPassword.addActionListener(e -> handleLogin());
        Component editorComp = cmbServerHost.getEditor().getEditorComponent();
        if (editorComp instanceof JTextField tf) {
            tf.addActionListener(e -> handleLogin());
        }
        txtServerPort.addActionListener(e -> handleLogin());
    }

    /**
     * Tự động quét các địa chỉ IPv4 đang hoạt động trên máy tính,
     * sắp xếp ưu tiên: Wi-Fi -> Ethernet vật lý -> Card khác -> localhost.
     */
    public static String[] detectLocalIpOptions() {
        List<String> wifiIps = new ArrayList<>();
        List<String> ethernetIps = new ArrayList<>();
        List<String> otherIps = new ArrayList<>();
        Map<String, Boolean> seen = new LinkedHashMap<>();

        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces != null) {
                for (NetworkInterface ni : Collections.list(interfaces)) {
                    try {
                        if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) {
                            continue;
                        }
                    } catch (Exception ignored) {
                        continue;
                    }
                    String name = ((ni.getName() != null ? ni.getName() : "") + " "
                            + (ni.getDisplayName() != null ? ni.getDisplayName() : "")).toLowerCase();
                    boolean isVirtualAdapter = name.contains("virtual") || name.contains("vmware")
                            || name.contains("vbox") || name.contains("hyper-v") || name.contains("vethernet")
                            || name.contains("wsl") || name.contains("loopback") || name.contains("radmin")
                            || name.contains("zerotier") || name.contains("tailscale") || name.contains("hamachi");
                    boolean isWifi = !isVirtualAdapter && (name.contains("wi-fi") || name.contains("wifi")
                            || name.contains("wlan") || name.contains("wireless") || name.contains("802.11"));
                    boolean isEthernet = !isVirtualAdapter && !isWifi && (name.contains("ethernet")
                            || name.contains("eth") || name.contains("lan") || name.contains("realtek")
                            || name.contains("intel"));

                    for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                        if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                            String ip = addr.getHostAddress();
                            if (seen.containsKey(ip)) {
                                continue;
                            }
                            seen.put(ip, true);
                            if (isWifi) {
                                wifiIps.add(ip + " (Wi-Fi)");
                            } else if (isEthernet) {
                                ethernetIps.add(ip + " (LAN)");
                            } else {
                                otherIps.add(ip);
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }

        List<String> result = new ArrayList<>();
        result.addAll(wifiIps);
        result.addAll(ethernetIps);
        result.addAll(otherIps);
        result.add("localhost (127.0.0.1)");
        return result.toArray(new String[0]);
    }

    private void styleKiComboBox(JComboBox<String> combo) {
        Color fieldBg = new Color(0x1E, 0x3A, 0x5F);
        combo.setUI(new javax.swing.plaf.basic.BasicComboBoxUI() {
            @Override
            protected JButton createArrowButton() {
                JButton btn = new JButton("▼");
                btn.setFont(new Font("Segoe UI", Font.PLAIN, 10));
                btn.setForeground(LanMonitorTheme.DARK_BORDER);
                btn.setBackground(fieldBg);
                btn.setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, LanMonitorTheme.DARK_BORDER));
                btn.setFocusPainted(false);
                btn.setContentAreaFilled(true);
                btn.setOpaque(true);
                btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                return btn;
            }
        });
        combo.setFont(LanMonitorTheme.FONT_BASE);
        combo.setBackground(fieldBg);
        combo.setForeground(LanMonitorTheme.TEXT_LIGHT);
        combo.setOpaque(true);
        combo.setBorder(new javax.swing.border.LineBorder(LanMonitorTheme.DARK_BORDER, 1));

        Component editorComp = combo.getEditor().getEditorComponent();
        if (editorComp instanceof JTextField tf) {
            tf.setUI(new javax.swing.plaf.basic.BasicTextFieldUI());
            tf.setBackground(fieldBg);
            tf.setForeground(LanMonitorTheme.TEXT_LIGHT);
            tf.setCaretColor(LanMonitorTheme.DARK_BORDER);
            tf.setSelectionColor(LanMonitorTheme.PURPLE_HEADER);
            tf.setSelectedTextColor(Color.WHITE);
            tf.setFont(LanMonitorTheme.FONT_BASE);
            tf.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
            tf.setOpaque(true);
        }
        combo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean isSelected, boolean cellHasFocus) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                lbl.setFont(LanMonitorTheme.FONT_BASE);
                lbl.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
                if (isSelected) {
                    lbl.setBackground(LanMonitorTheme.PURPLE_HEADER);
                    lbl.setForeground(Color.WHITE);
                } else {
                    lbl.setBackground(new Color(0x1E, 0x29, 0x3B));
                    lbl.setForeground(LanMonitorTheme.TEXT_LIGHT);
                }
                return lbl;
            }
        });
    }

    /** Ki Input Field style: nền navy tối, chữ trắng ngà, viền vàng SS. */
    private void styleKiField(JTextField field) {
        field.setBackground(new Color(0x1E, 0x3A, 0x5F));
        field.setForeground(LanMonitorTheme.TEXT_LIGHT);
        field.setCaretColor(LanMonitorTheme.DARK_BORDER);
        field.setBorder(BorderFactory.createCompoundBorder(
                new javax.swing.border.LineBorder(LanMonitorTheme.DARK_BORDER, 1),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));
        field.setFont(LanMonitorTheme.FONT_BASE);
        field.setOpaque(true);
    }

    private void initServerStatusCheck() {
        refreshServerStatus();
        statusCheckTimer = new javax.swing.Timer(2000, e -> refreshServerStatus());
        statusCheckTimer.start();
    }

    private void refreshServerStatus() {
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() {
                return processManager.isPortInUse(9999);
            }

            @Override
            protected void done() {
                try {
                    boolean online = get();
                    serverOnline = online;
                    SwingUtilities.invokeLater(() -> {
                        serverStatusLabel
                                .setText(online ? "● Server: ĐANG HOẠT ĐỘNG (Cổng 9999)" : "● Server: ĐANG TẮT");
                        serverStatusLabel.setForeground(online ? LanMonitorTheme.GREEN_BTN : LanMonitorTheme.RED_BTN);
                        if (!"Đang khởi động...".equals(btnStartServer.getText())
                                && !"Đang tắt Server...".equals(btnStartServer.getText())) {
                            btnStartServer.setEnabled(true);
                            btnStartServer.setText(online ? "TẮT SERVER" : "KHỞI ĐỘNG SERVER");
                            btnStartServer.repaint();
                        }
                    });
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    System.err.println("[AdminLoginFrame] Status check interrupted: " + e.getMessage());
                } catch (ExecutionException e) {
                    System.err.println("[AdminLoginFrame] Status check failed: "
                            + (e.getCause() != null ? e.getCause().getMessage() : e.getMessage()));
                }
            }
        }.execute();
    }

    private void toggleServerFromLogin() {
        if (serverOnline) {
            stopServerFromLogin();
        } else {
            startServerFromLogin();
        }
    }

    private void stopServerFromLogin() {
        btnStartServer.setEnabled(false);
        btnStartServer.setText("Đang tắt Server...");
        new Thread(() -> {
            processManager.stopServer();
            try {
                if (processManager.isPortInUse(9999)) {
                    AdminTcpClient tmp = new AdminTcpClient();
                    tmp.connect("127.0.0.1", 9999);
                    tmp.sendCommand("ADMIN_LOGIN:admin:123456");
                    Thread.sleep(150);
                    tmp.sendCommand("SHUTDOWN_SERVER");
                    Thread.sleep(250);
                    tmp.disconnect();
                }
            } catch (Exception ignored) {
            }
            SwingUtilities.invokeLater(() -> {
                serverOnline = false;
                serverStatusLabel.setText("● Server: ĐANG TẮT");
                serverStatusLabel.setForeground(LanMonitorTheme.RED_BTN);
                btnStartServer.setEnabled(true);
                btnStartServer.setText("KHỞI ĐỘNG SERVER");
                btnStartServer.repaint();
                showStatus("Server đã tắt.", LanMonitorTheme.TEXT_MUTED);
            });
        }, "LoginServerStopThread").start();
    }

    private void startServerFromLogin() {
        btnStartServer.setEnabled(false);
        btnStartServer.setText("Đang khởi động...");
        new Thread(() -> {
            try {
                processManager.startServer();
                javax.swing.Timer checkTimer = new javax.swing.Timer(1200, evt -> {
                    new SwingWorker<Boolean, Void>() {
                        @Override
                        protected Boolean doInBackground() {
                            return processManager.isPortInUse(9999);
                        }

                        @Override
                        protected void done() {
                            try {
                                boolean online = get();
                                serverOnline = online;
                                SwingUtilities.invokeLater(() -> {
                                    serverStatusLabel.setText(
                                            online ? "● Server: ĐANG HOẠT ĐỘNG (Cổng 9999)" : "● Server: ĐANG TẮT");
                                    serverStatusLabel.setForeground(
                                            online ? LanMonitorTheme.GREEN_BTN : LanMonitorTheme.RED_BTN);
                                    btnStartServer.setEnabled(true);
                                    btnStartServer.setText(online ? "TẮT SERVER" : "KHỞI ĐỘNG SERVER");
                                    btnStartServer.repaint();
                                    if (online) {
                                        enableLoginButton();
                                    }
                                });
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                                System.err.println("[AdminLoginFrame] Port check interrupted: " + e.getMessage());
                                resetStartButton();
                            } catch (ExecutionException e) {
                                System.err.println("[AdminLoginFrame] Port check failed: "
                                        + (e.getCause() != null ? e.getCause().getMessage() : e.getMessage()));
                                resetStartButton();
                            }
                        }
                    }.execute();
                });
                checkTimer.setRepeats(false);
                checkTimer.start();
            } catch (IOException ex) {
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(this, "Lỗi khởi động server: " + ex.getMessage(), "Lỗi",
                            JOptionPane.ERROR_MESSAGE);
                    resetStartButton();
                });
            }
        }, "LoginServerStartThread").start();
    }

    private void resetStartButton() {
        SwingUtilities.invokeLater(() -> {
            btnStartServer.setEnabled(true);
            btnStartServer.setText("KHỞI ĐỘNG SERVER");
        });
    }

    private void handleLogin() {
        if (!btnLogin.isEnabled()) {
            return;
        }
        String username = txtUsername.getText().trim();
        String password = new String(txtPassword.getPassword());
        Object selectedHost = cmbServerHost.getEditor().getItem();
        String rawHost = selectedHost != null ? selectedHost.toString().trim() : "";
        String host = rawHost.contains(" ") ? rawHost.substring(0, rawHost.indexOf(' ')).trim() : rawHost;
        String portStr = txtServerPort.getText().trim();

        if (username.isEmpty()) {
            showStatus("Vui lòng nhập tài khoản!", LanMonitorTheme.RED_BTN);
            txtUsername.requestFocus();
            return;
        }
        if (password.isEmpty()) {
            showStatus("Vui lòng nhập mật khẩu!", LanMonitorTheme.RED_BTN);
            txtPassword.requestFocus();
            return;
        }
        if (host.isEmpty()) {
            showStatus("Vui lòng chọn hoặc nhập Server IP!", LanMonitorTheme.RED_BTN);
            cmbServerHost.requestFocus();
            return;
        }
        if (portStr.isEmpty()) {
            showStatus("Vui lòng nhập Server Port!", LanMonitorTheme.RED_BTN);
            txtServerPort.requestFocus();
            return;
        }

        int port;
        try {
            port = Integer.parseInt(portStr);
        } catch (NumberFormatException ex) {
            showStatus("Port phải là số nguyên!", LanMonitorTheme.RED_BTN);
            txtServerPort.requestFocus();
            return;
        }

        btnLogin.setEnabled(false);
        showStatus("Đang đăng nhập...", LanMonitorTheme.BLUE_BTN);

        new Thread(() -> {
            try {
                if (tcpClient == null || !tcpClient.isConnected()) {
                    tcpClient = new AdminTcpClient();
                    tcpClient.setMessageListener(this::handleServerMessage);
                    tcpClient.connect(host, port);
                    Thread.sleep(500);
                }
                tcpClient.sendCommand("ADMIN_LOGIN:" + username + ":" + password);
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    showStatus("Không thể kết nối server: " + ex.getMessage(), LanMonitorTheme.RED_BTN);
                    btnLogin.setEnabled(true);
                });
            }
        }).start();
    }

    private void handleServerMessage(String message) {
        SwingUtilities.invokeLater(() -> {
            if (message.startsWith("ADMIN_OK")) {
                if (statusCheckTimer != null) {
                    statusCheckTimer.stop();
                }
                showStatus("Đăng nhập thành công!", LanMonitorTheme.GREEN_BTN);
                String user = txtUsername.getText().trim();
                dispose();
                new AdminMainFrame(tcpClient, processManager, user);
            } else if (message.startsWith("ADMIN_FAIL")) {
                showStatus("Sai tài khoản hoặc mật khẩu", LanMonitorTheme.RED_BTN);
                btnLogin.setEnabled(true);
            } else if (message.startsWith("ERROR:")) {
                showStatus(message.substring(6), LanMonitorTheme.RED_BTN);
                btnLogin.setEnabled(true);
            }
        });
    }

    private void openRegisterDialog() {
        JDialog dialog = new JDialog(this, "Đăng ký tài khoản Giám thị", true);
        dialog.setSize(400, 340);
        dialog.setLocationRelativeTo(this);
        dialog.setResizable(false);

        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(LanMonitorTheme.DARK_CARD);
        panel.setBorder(BorderFactory.createEmptyBorder(20, 28, 20, 28));

        JLabel lblTitle = new JLabel("ĐĂNG KÝ TÀI KHOẢN MỚI");
        lblTitle.setFont(LanMonitorTheme.FONT_BOLD.deriveFont(16f));
        lblTitle.setForeground(LanMonitorTheme.DARK_BORDER);
        lblTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        panel.add(lblTitle);
        panel.add(Box.createVerticalStrut(14));

        JTextField tfUser = new JTextField(20);
        styleKiField(tfUser);
        JPasswordField tfPass = new JPasswordField(20);
        styleKiField(tfPass);
        JPasswordField tfConfirm = new JPasswordField(20);
        styleKiField(tfConfirm);

        panel.add(createRegField("Tên tài khoản:", tfUser));
        panel.add(Box.createVerticalStrut(10));
        panel.add(createRegField("Mật khẩu:", tfPass));
        panel.add(Box.createVerticalStrut(10));
        panel.add(createRegField("Nhập lại mật khẩu:", tfConfirm));
        panel.add(Box.createVerticalStrut(14));

        JLabel lblMsg = new JLabel(" ");
        lblMsg.setFont(LanMonitorTheme.FONT_SMALL.deriveFont(Font.BOLD));
        lblMsg.setForeground(LanMonitorTheme.RED_BTN);
        lblMsg.setAlignmentX(Component.CENTER_ALIGNMENT);
        panel.add(lblMsg);
        panel.add(Box.createVerticalStrut(8));

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        btnRow.setOpaque(false);
        JButton btnOk = LanMonitorTheme.createPrimaryButton("Đăng ký", LanMonitorTheme.GREEN_BTN);
        JButton btnCancel = LanMonitorTheme.createSecondaryButton("Hủy");
        btnRow.add(btnOk);
        btnRow.add(btnCancel);
        panel.add(btnRow);

        btnCancel.addActionListener(e -> dialog.dispose());
        btnOk.addActionListener(e -> {
            String u = tfUser.getText().trim();
            String p = new String(tfPass.getPassword()).trim();
            String c = new String(tfConfirm.getPassword()).trim();

            if (u.isEmpty() || p.isEmpty()) {
                lblMsg.setForeground(LanMonitorTheme.RED_BTN);
                lblMsg.setText("Vui lòng nhập đầy đủ tài khoản và mật khẩu!");
                return;
            }
            if (!p.equals(c)) {
                lblMsg.setForeground(LanMonitorTheme.RED_BTN);
                lblMsg.setText("Mật khẩu nhập lại không khớp!");
                return;
            }

            Object selectedHost = cmbServerHost.getEditor().getItem();
            String rawHost = selectedHost != null ? selectedHost.toString().trim() : "localhost";
            String host = rawHost.contains(" ") ? rawHost.substring(0, rawHost.indexOf(' ')).trim() : rawHost;
            int port;
            try {
                port = Integer.parseInt(txtServerPort.getText().trim());
            } catch (Exception ex) {
                port = 9999;
            }

            btnOk.setEnabled(false);
            lblMsg.setForeground(LanMonitorTheme.DARK_BORDER);
            lblMsg.setText("Đang gửi yêu cầu đăng ký...");

            final int targetPort = port;
            new Thread(() -> {
                AdminTcpClient regClient = new AdminTcpClient();
                try {
                    regClient.setMessageListener(msg -> {
                        if (msg.startsWith("ADMIN_REGISTER_OK")) {
                            SwingUtilities.invokeLater(() -> {
                                txtUsername.setText(u);
                                txtPassword.setText(p);
                                showStatus("Đăng ký tài khoản '" + u + "' thành công! Bạn có thể đăng nhập.",
                                        LanMonitorTheme.GREEN_BTN);
                                dialog.dispose();
                            });
                            regClient.disconnect();
                        } else if (msg.startsWith("ADMIN_REGISTER_FAIL:")) {
                            String err = msg.substring("ADMIN_REGISTER_FAIL:".length());
                            SwingUtilities.invokeLater(() -> {
                                lblMsg.setForeground(LanMonitorTheme.RED_BTN);
                                lblMsg.setText(err);
                                btnOk.setEnabled(true);
                            });
                            regClient.disconnect();
                        }
                    });
                    regClient.connect(host, targetPort);
                    Thread.sleep(200);
                    regClient.sendCommand("ADMIN_REGISTER:" + u + ":" + p);
                } catch (Exception ex) {
                    SwingUtilities.invokeLater(() -> {
                        lblMsg.setForeground(LanMonitorTheme.RED_BTN);
                        lblMsg.setText("Không thể kết nối Server (hãy bấm Khởi động Server trước)!");
                        btnOk.setEnabled(true);
                    });
                }
            }, "AdminRegisterThread").start();
        });

        dialog.setContentPane(panel);
        dialog.setVisible(true);
    }

    private JPanel createRegField(String labelText, JComponent field) {
        JPanel p = new JPanel(new BorderLayout(4, 3));
        p.setOpaque(false);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        JLabel lbl = new JLabel(labelText);
        lbl.setFont(LanMonitorTheme.FONT_BOLD);
        lbl.setForeground(LanMonitorTheme.DARK_BORDER);
        p.add(lbl, BorderLayout.NORTH);
        p.add(field, BorderLayout.CENTER);
        return p;
    }

    private void enableLoginButton() {
        btnLogin.setEnabled(true);
        lblStatus.setText("Server đã sẵn sàng. Bạn có thể đăng nhập.");
        lblStatus.setForeground(LanMonitorTheme.GREEN_BTN);
    }

    private void showStatus(String msg, Color color) {
        lblStatus.setText(msg);
        lblStatus.setForeground(color);
    }
}
