package com.vku.lanmonitor.admin.ui;

import com.vku.lanmonitor.admin.net.AdminMessageDispatcher;
import com.vku.lanmonitor.admin.net.AdminTcpClient;
import com.vku.lanmonitor.admin.service.ProcessManager;
import com.vku.lanmonitor.admin.ui.theme.LanMonitorTheme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Main Admin Dashboard frame with streamlined header controls,
 * active tab indicator, popup server logs, and dual-column dashboard.
 */
public class AdminMainFrame extends JFrame {

    private final AdminTcpClient tcpClient;
    private final AdminMessageDispatcher dispatcher;
    private final ProcessManager processManager;
    private final ServerLogPanel logPanel;
    private final String adminUsername;

    private JLabel statusBadge;
    private JButton btnStartServer;
    private JButton btnStopServer;
    private JPanel contentPanel;
    private CardLayout cardLayout;
    private String activeTabId = "dashboard";
    private final Map<String, JButton> tabButtons = new LinkedHashMap<>();
    private javax.swing.Timer portStatusTimer;
    private javax.swing.Timer clockTimer;

    public AdminMainFrame(AdminTcpClient tcpClient) {
        this(tcpClient, new ProcessManager(), "admin");
    }

    public AdminMainFrame(AdminTcpClient tcpClient, ProcessManager sharedProcessManager, String adminUsername) {
        super("Admin Dashboard - LAN Monitor");
        this.tcpClient = tcpClient;
        this.dispatcher = new AdminMessageDispatcher();
        this.adminUsername = (adminUsername == null || adminUsername.isEmpty()) ? "admin" : adminUsername;
        tcpClient.setMessageListener(dispatcher::dispatch);

        this.processManager = sharedProcessManager != null ? sharedProcessManager : new ProcessManager();
        this.logPanel = new ServerLogPanel();

        this.processManager.setLogListener(logPanel::appendLine);

        dispatcher.addHandler(msg -> {
            if (msg.startsWith("SERVER_LOG:")) {
                String logText = msg.substring("SERVER_LOG:".length());
                logPanel.appendLine(logText);
            }
        });

        LanMonitorTheme.applyGlobalStyle();

        setLayout(new BorderLayout());
        initComponents();

        setSize(1520, 900);
        setMinimumSize(new Dimension(1180, 700));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                handleExit();
            }
        });

        setVisible(true);
    }

    private void initComponents() {
        // ---- Header Panel ----
        JPanel headerPanel = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                GradientPaint gp = new GradientPaint(
                        0, 0, LanMonitorTheme.PURPLE_HEADER,
                        getWidth(), 0, new Color(0xEA, 0x58, 0x0C));
                g2.setPaint(gp);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        headerPanel.setPreferredSize(new Dimension(1520, 68));
        headerPanel.setBorder(BorderFactory.createEmptyBorder(10, 22, 10, 22));
        headerPanel.setDoubleBuffered(true);

        // Header West: Logo & Title
        JPanel headerWest = new JPanel(new GridLayout(2, 1, 0, 2));
        headerWest.setOpaque(false);
        JLabel mainTitle = new JLabel("LAN MONITOR");
        mainTitle.setFont(LanMonitorTheme.FONT_TITLE.deriveFont(Font.BOLD, 22f));
        mainTitle.setForeground(Color.WHITE);
        JLabel subTitle = new JLabel("HỆ THỐNG GIÁM SÁT & QUẢN LÝ THI PHÒNG MÁY LAN");
        subTitle.setFont(LanMonitorTheme.FONT_SMALL.deriveFont(Font.BOLD, 11f));
        subTitle.setForeground(new Color(0xFF, 0xED, 0xD5));
        headerWest.add(mainTitle);
        headerWest.add(subTitle);
        headerPanel.add(headerWest, BorderLayout.WEST);

        // Header East: SERVER Controls, Status Badge, Log button, Logout button
        JPanel headerEast = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 8));
        headerEast.setOpaque(false);

        JLabel lblServerTag = new JLabel("MÁY CHỦ (9999):");
        lblServerTag.setFont(LanMonitorTheme.FONT_BOLD);
        lblServerTag.setForeground(Color.WHITE);

        statusBadge = new JLabel("HOẠT ĐỘNG", SwingConstants.CENTER);
        statusBadge.setOpaque(true);
        statusBadge.setBackground(LanMonitorTheme.GREEN_BTN);
        statusBadge.setForeground(Color.WHITE);
        statusBadge.setFont(LanMonitorTheme.FONT_BOLD);
        statusBadge.setBorder(BorderFactory.createCompoundBorder(
                new javax.swing.border.LineBorder(new Color(255, 255, 255, 120), 1),
                BorderFactory.createEmptyBorder(5, 12, 5, 12)));

        btnStartServer = LanMonitorTheme.createPrimaryButton("Bật Server", LanMonitorTheme.GREEN_BTN);
        btnStartServer.setEnabled(false);
        btnStartServer.addActionListener(e -> startServerAction());

        btnStopServer = LanMonitorTheme.createPrimaryButton("Tắt Server", LanMonitorTheme.RED_BTN);
        btnStopServer.addActionListener(e -> stopServerAction());

        JButton btnShowLog = LanMonitorTheme.createSecondaryButton("Nhật ký Server");
        btnShowLog.addActionListener(e -> openLogDialog());

        String currentIp = tcpClient.getConnectedHost();
        String[] ipOptions = AdminLoginFrame.detectLocalIpOptions();
        JComboBox<String> cmbHeaderIp = new JComboBox<>(ipOptions);
        cmbHeaderIp.setFont(LanMonitorTheme.FONT_BOLD.deriveFont(13f));
        cmbHeaderIp.setPreferredSize(new Dimension(205, 34));
        cmbHeaderIp.setToolTipText("Danh sách IP máy chủ (chọn để sao chép nhanh)");
        for (int i = 0; i < ipOptions.length; i++) {
            if (ipOptions[i].startsWith(currentIp)) {
                cmbHeaderIp.setSelectedIndex(i);
                break;
            }
        }
        cmbHeaderIp.addActionListener(e -> {
            Object sel = cmbHeaderIp.getSelectedItem();
            if (sel != null) {
                String raw = sel.toString().trim();
                String cleanIp = raw.contains(" ") ? raw.substring(0, raw.indexOf(' ')).trim() : raw;
                java.awt.datatransfer.StringSelection ss = new java.awt.datatransfer.StringSelection(cleanIp);
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(ss, null);
            }
        });

        JButton btnLogout = LanMonitorTheme.createKiButton(
                "ĐĂNG XUẤT",
                new Color(0xB9, 0x1C, 0x1C),
                new Color(0x7F, 0x1D, 0x1D));
        btnLogout.addActionListener(e -> handleLogout());

        headerEast.add(lblServerTag);
        headerEast.add(cmbHeaderIp);
        headerEast.add(statusBadge);
        headerEast.add(btnStartServer);
        headerEast.add(btnStopServer);
        headerEast.add(btnShowLog);
        headerEast.add(btnLogout);
        headerPanel.add(headerEast, BorderLayout.EAST);

        // ---- Navigation Tab Bar ----
        JPanel menuBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        menuBar.setBackground(new Color(0x0F, 0x17, 0x2A));
        menuBar.setBorder(BorderFactory.createEmptyBorder(2, 16, 2, 16));

        menuBar.add(createTabButton("Bảng giám sát trực tuyến", "dashboard"));
        menuBar.add(createTabButton("Quản lý ngân hàng đề thi", "quan-ly-de-thi"));
        menuBar.add(createTabButton("Cấu hình Whitelist", "cau-hinh"));
        updateTabStyles();

        JPanel topContainer = new JPanel(new BorderLayout());
        topContainer.add(headerPanel, BorderLayout.CENTER);
        topContainer.add(menuBar, BorderLayout.SOUTH);
        add(topContainer, BorderLayout.NORTH);

        // ---- Main Workspace ----
        cardLayout = new CardLayout();
        contentPanel = new JPanel(cardLayout);

        DashboardPanel dashboardPanel = new DashboardPanel(tcpClient, dispatcher);
        QuizEditorPanel quizEditorPanel = new QuizEditorPanel(tcpClient, dispatcher);
        ConfigPanel configPanel = new ConfigPanel(tcpClient, dispatcher);

        contentPanel.add(dashboardPanel, "dashboard");
        contentPanel.add(quizEditorPanel, "quan-ly-de-thi");
        contentPanel.add(configPanel, "cau-hinh");

        add(contentPanel, BorderLayout.CENTER);

        // ---- Status Bar ----
        JPanel statusBar = new JPanel(new BorderLayout());
        statusBar.setBackground(new Color(0x0F, 0x17, 0x2A));
        statusBar.setBorder(BorderFactory.createEmptyBorder(4, 16, 4, 16));

        String hubEndpoint = tcpClient.getConnectedHost() + ":" + tcpClient.getConnectedPort();
        JLabel leftStatus = new JLabel("Giám thị: " + adminUsername + "  |  Kết nối Server Hub: " + hubEndpoint);
        leftStatus.setFont(LanMonitorTheme.FONT_SMALL);
        leftStatus.setForeground(new Color(0xCB, 0xD5, 0xE1));
        statusBar.add(leftStatus, BorderLayout.WEST);

        JPanel statusEast = new JPanel(new FlowLayout(FlowLayout.RIGHT, 14, 0));
        statusEast.setOpaque(false);
        JLabel timeLbl = new JLabel("Thời gian: " + new SimpleDateFormat("HH:mm:ss").format(new Date()));
        timeLbl.setFont(LanMonitorTheme.FONT_SMALL.deriveFont(Font.BOLD));
        timeLbl.setForeground(LanMonitorTheme.DARK_BORDER);
        JLabel pathLbl = new JLabel("Thư mục: " + ProcessManager.getBaseDir());
        pathLbl.setFont(LanMonitorTheme.FONT_SMALL);
        pathLbl.setForeground(LanMonitorTheme.TEXT_MUTED);
        statusEast.add(pathLbl);
        statusEast.add(timeLbl);
        statusBar.add(statusEast, BorderLayout.EAST);

        add(statusBar, BorderLayout.SOUTH);

        // Timer kiểm tra trạng thái Server cổng 9999
        portStatusTimer = new javax.swing.Timer(2000, e -> {
            new Thread(() -> {
                boolean online = processManager.isPortInUse(9999);
                SwingUtilities.invokeLater(() -> {
                    statusBadge.setText(online ? "HOẠT ĐỘNG" : "ĐANG TẮT");
                    statusBadge.setBackground(online ? LanMonitorTheme.GREEN_BTN : LanMonitorTheme.RED_BTN);
                    btnStartServer.setEnabled(!online);
                    btnStopServer.setEnabled(online);
                });
            }, "StatusCheckThread").start();
        });
        portStatusTimer.start();

        clockTimer = new Timer(1000,
                e -> timeLbl.setText("Thời gian: " + new SimpleDateFormat("HH:mm:ss").format(new Date())));
        clockTimer.start();
    }

    private void startServerAction() {
        btnStartServer.setEnabled(false);
        new Thread(() -> {
            try {
                processManager.startServer();
                Thread.sleep(2500);
                if (!tcpClient.isConnected()) {
                    try {
                        tcpClient.connect(tcpClient.getConnectedHost(), tcpClient.getConnectedPort());
                        tcpClient.sendCommand("ADMIN_LOGIN:admin:123456");
                    } catch (Exception ignored) {
                    }
                }
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(this, "Lỗi bật server: " + ex.getMessage(), "Lỗi",
                            JOptionPane.ERROR_MESSAGE);
                    btnStartServer.setEnabled(true);
                });
            }
        }).start();
    }

    private void stopServerAction() {
        int confirm = JOptionPane.showConfirmDialog(this,
                "Bạn có chắc muốn tắt Máy chủ (Server Hub)?\nCác máy trạm đang thi sẽ tạm ngắt kết nối.",
                "Xác nhận tắt Server",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        btnStopServer.setEnabled(false);
        new Thread(() -> {
            if (tcpClient != null && tcpClient.isConnected()) {
                tcpClient.sendCommand("SHUTDOWN_SERVER");
            }
            processManager.stopServer();
        }).start();
    }

    private void openLogDialog() {
        JDialog logDialog = new JDialog(this, "Nhật ký hoạt động Server Hub", false);
        logDialog.setSize(950, 580);
        logDialog.setLocationRelativeTo(this);
        logDialog.setLayout(new BorderLayout());
        logDialog.add(logPanel, BorderLayout.CENTER);
        logDialog.setVisible(true);
    }

    private JButton createTabButton(String text, String id) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean active = id.equals(activeTabId);
                if (active) {
                    g2.setColor(new Color(0x1E, 0x29, 0x3B));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                    g2.setColor(LanMonitorTheme.DARK_BORDER);
                    g2.fillRoundRect(8, getHeight() - 3, getWidth() - 16, 3, 2, 2);
                } else if (getModel().isRollover()) {
                    g2.setColor(new Color(0x1E, 0x29, 0x3B, 140));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setBorder(BorderFactory.createEmptyBorder(7, 16, 8, 16));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.addActionListener(e -> switchTab(id));
        tabButtons.put(id, btn);
        return btn;
    }

    private void updateTabStyles() {
        for (Map.Entry<String, JButton> entry : tabButtons.entrySet()) {
            boolean active = entry.getKey().equals(activeTabId);
            JButton btn = entry.getValue();
            btn.setFont(active ? LanMonitorTheme.FONT_BOLD : LanMonitorTheme.FONT_BASE);
            btn.setForeground(active ? Color.WHITE : LanMonitorTheme.TEXT_MUTED);
            btn.repaint();
        }
    }

    private void switchTab(String tabId) {
        this.activeTabId = tabId;
        cardLayout.show(contentPanel, tabId);
        updateTabStyles();
    }

    private void stopTimers() {
        if (portStatusTimer != null) {
            portStatusTimer.stop();
        }
        if (clockTimer != null) {
            clockTimer.stop();
        }
    }

    private void handleExit() {
        int choice = JOptionPane.showConfirmDialog(this,
                "Bạn muốn đóng Bảng điều khiển Giám thị và tắt luôn Máy chủ (Server Hub)?",
                "Thoát hệ thống Giám thị",
                JOptionPane.YES_NO_CANCEL_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        if (choice == JOptionPane.CANCEL_OPTION || choice == JOptionPane.CLOSED_OPTION) {
            return;
        }
        boolean shutdownServer = (choice == JOptionPane.YES_OPTION);
        stopTimers();
        dispose();
        new Thread(() -> {
            try {
                if (shutdownServer && tcpClient != null && tcpClient.isConnected()) {
                    tcpClient.sendCommand("SHUTDOWN_SERVER");
                    Thread.sleep(250);
                }
                if (tcpClient != null) {
                    tcpClient.disconnect();
                }
            } catch (Exception ignored) {
            }
            if (shutdownServer) {
                try {
                    processManager.stopAll();
                } catch (Exception ignored) {
                }
            }
            System.exit(0);
        }).start();
    }

    private void handleLogout() {
        int confirm = JOptionPane.showConfirmDialog(this,
                "Bạn có chắc muốn đăng xuất khỏi phiên làm việc?",
                "Xác nhận đăng xuất",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        if (confirm == JOptionPane.YES_OPTION) {
            stopTimers();
            dispose();
            new Thread(() -> {
                try {
                    if (tcpClient != null) {
                        tcpClient.disconnect();
                    }
                } catch (Exception ignored) {
                }
            }, "AdminLogoutThread").start();
            SwingUtilities.invokeLater(() -> new AdminLoginFrame().setVisible(true));
        }
    }
}
