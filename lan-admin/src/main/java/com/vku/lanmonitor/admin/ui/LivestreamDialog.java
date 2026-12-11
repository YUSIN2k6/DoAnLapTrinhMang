package com.vku.lanmonitor.admin.ui;

import com.vku.lanmonitor.admin.net.AdminMessageDispatcher;
import com.vku.lanmonitor.admin.net.AdminTcpClient;
import com.vku.lanmonitor.admin.ui.theme.LanMonitorTheme;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.Base64;
import java.util.function.Consumer;

public class LivestreamDialog extends JDialog {
    private final AdminTcpClient tcpClient;
    private final AdminMessageDispatcher dispatcher;
    private final String clientId;
    private final JLabel imageLabel;
    private final JLabel statusLabel;
    private javax.swing.Timer captureTimer;
    private Consumer<String> messageHandler;

    public LivestreamDialog(JFrame parent, AdminTcpClient tcpClient,
                            AdminMessageDispatcher dispatcher,
                            String clientId, String pcName) {
        super(parent, "Xem màn hình trực tiếp - " + pcName, false);
        this.tcpClient = tcpClient;
        this.dispatcher = dispatcher;
        this.clientId = clientId;

        setSize(1120, 760);
        setLocationRelativeTo(parent);
        setLayout(new BorderLayout());

        JPanel north = new JPanel(new BorderLayout());
        north.setBackground(LanMonitorTheme.DARK_SIDEBAR);
        north.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));

        JLabel title = new JLabel("● TRỰC TIẾP MÀN HÌNH: " + pcName + "  [" + clientId + "]");
        title.setFont(LanMonitorTheme.FONT_BOLD.deriveFont(15f));
        title.setForeground(Color.WHITE);
        north.add(title, BorderLayout.WEST);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btnPanel.setOpaque(false);
        JButton btnCapture = LanMonitorTheme.createPrimaryButton("Chụp ảnh minh chứng", LanMonitorTheme.RED_BTN);
        JButton btnClose = LanMonitorTheme.createSecondaryButton("Đóng");
        btnPanel.add(btnCapture);
        btnPanel.add(btnClose);
        north.add(btnPanel, BorderLayout.EAST);
        add(north, BorderLayout.NORTH);

        imageLabel = new JLabel("Đang kết nối luồng hình ảnh...", SwingConstants.CENTER);
        imageLabel.setOpaque(true);
        imageLabel.setBackground(new Color(0x0B, 0x0F, 0x19));
        imageLabel.setForeground(LanMonitorTheme.TEXT_MUTED);
        imageLabel.setFont(LanMonitorTheme.FONT_TITLE);
        add(imageLabel, BorderLayout.CENTER);

        statusLabel = new JLabel("Đang khởi tạo luồng chụp màn hình thời gian thực...");
        statusLabel.setOpaque(true);
        statusLabel.setBackground(LanMonitorTheme.DARK_SIDEBAR);
        statusLabel.setForeground(LanMonitorTheme.TEXT_LIGHT);
        statusLabel.setFont(LanMonitorTheme.FONT_SMALL);
        statusLabel.setBorder(BorderFactory.createEmptyBorder(6, 16, 6, 16));
        add(statusLabel, BorderLayout.SOUTH);

        messageHandler = this::handleServerMessage;
        dispatcher.addHandler(messageHandler);

        captureTimer = new javax.swing.Timer(500, e -> tcpClient.sendCommand("CAPTURE:" + clientId));
        captureTimer.start();

        tcpClient.sendCommand("CAPTURE:" + clientId);

        btnCapture.addActionListener(e -> {
            tcpClient.sendCommand("SAVE_FRAME:" + clientId);
            statusLabel.setForeground(LanMonitorTheme.DARK_BORDER);
            statusLabel.setText("Đang lưu ảnh minh chứng...");
        });
        btnClose.addActionListener(e -> dispose());

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                cleanup();
            }
        });

        setVisible(true);
    }

    private void handleServerMessage(String message) {
        if (message.startsWith("SCREEN_STREAM:")) {
            String rest = message.substring("SCREEN_STREAM:".length());
            int firstColon = rest.indexOf(':');
            if (firstColon < 0) return;
            int secondColon = rest.indexOf(':', firstColon + 1);
            if (secondColon < 0) return;
            String senderId = rest.substring(0, secondColon);
            if (!senderId.equals(clientId)) {
                return;
            }
            String base64 = rest.substring(secondColon + 1);
            SwingUtilities.invokeLater(() -> updateImage(base64));
        } else if (message.startsWith("SAVE_FRAME_OK:")) {
            String fileName = message.substring("SAVE_FRAME_OK:".length());
            SwingUtilities.invokeLater(() -> {
                statusLabel.setForeground(new Color(0x4A, 0xDE, 0x80));
                statusLabel.setText("✔ Đã lưu ảnh minh chứng tại: images/" + fileName);
            });
        }
    }

    private void updateImage(String base64) {
        try {
            byte[] bytes = Base64.getDecoder().decode(base64);
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
            if (img == null) return;

            int lw = imageLabel.getWidth();
            int lh = imageLabel.getHeight();
            if (lw <= 0 || lh <= 0) {
                imageLabel.setIcon(new ImageIcon(img));
                imageLabel.setText("");
                return;
            }
            double scale = Math.min((double) lw / img.getWidth(),
                                    (double) lh / img.getHeight());
            int nw = Math.max(1, (int) (img.getWidth() * scale));
            int nh = Math.max(1, (int) (img.getHeight() * scale));
            Image scaled = img.getScaledInstance(nw, nh, Image.SCALE_SMOOTH);
            imageLabel.setIcon(new ImageIcon(scaled));
            imageLabel.setText("");
            if (!statusLabel.getText().startsWith("✔ Đã lưu ảnh")) {
                statusLabel.setForeground(LanMonitorTheme.TEXT_MUTED);
                statusLabel.setText("Luồng trực tiếp ổn định — Cập nhật lúc: "
                        + new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date()));
            }
        } catch (Exception e) {
            statusLabel.setForeground(LanMonitorTheme.RED_BTN);
            statusLabel.setText("Lỗi giải mã hình ảnh: " + e.getMessage());
        }
    }

    private void cleanup() {
        if (captureTimer != null) captureTimer.stop();
        if (messageHandler != null) dispatcher.removeHandler(messageHandler);
    }

    @Override
    public void dispose() {
        cleanup();
        super.dispose();
    }
}
