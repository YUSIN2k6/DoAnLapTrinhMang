package com.vku.lanmonitor.student.ui;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vku.lanmonitor.student.net.StudentTcpClient;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.Map;

public class StudentHomeFrame extends JFrame {
    private final String studentId;
    private final StudentTcpClient tcpClient;
    private final DefaultListModel<String> listModel;
    private final JList<String> quizList;
    private final JLabel lblStatus;
    private List<Map<String, Object>> quizzesData;

    public StudentHomeFrame(String studentId, StudentTcpClient sharedClient) {
        super("Phòng chờ - LAN Monitor");
        this.studentId = studentId;
        this.tcpClient = sharedClient;

        setSize(1050, 720);
        setMinimumSize(new Dimension(820, 560));
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setLocationRelativeTo(null);
        setExtendedState(JFrame.MAXIMIZED_BOTH);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                int c = JOptionPane.showConfirmDialog(StudentHomeFrame.this,
                        "Bạn có chắc muốn thoát ứng dụng thi?",
                        "Xác nhận", JOptionPane.YES_NO_OPTION);
                if (c == JOptionPane.YES_OPTION) {
                    handleExit();
                }
            }
        });

        // NORTH — Modern Header
        JPanel north = new JPanel(new BorderLayout());
        north.setBackground(StudentTheme.DARK_NAVY);
        north.setBorder(new EmptyBorder(14, 28, 14, 28));

        JPanel titleBox = new JPanel(new GridLayout(2, 1, 0, 2));
        titleBox.setOpaque(false);
        JLabel lblAppTitle = new JLabel("PHÒNG CHỜ THI TRẮC NGHIỆM");
        lblAppTitle.setFont(StudentTheme.FONT_TITLE);
        lblAppTitle.setForeground(Color.WHITE);
        JLabel lblSub = new JLabel("Chọn đề thi bên dưới và nhấn \"Bắt đầu làm bài thi\"");
        lblSub.setFont(StudentTheme.FONT_SMALL);
        lblSub.setForeground(new Color(0x94, 0xA3, 0xB8));
        titleBox.add(lblAppTitle);
        titleBox.add(lblSub);
        north.add(titleBox, BorderLayout.WEST);

        JPanel rightBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 6));
        rightBox.setOpaque(false);
        JLabel lblStudentBadge = new JLabel("● Thí sinh: " + studentId);
        lblStudentBadge.setFont(StudentTheme.FONT_BOLD);
        lblStudentBadge.setForeground(StudentTheme.ACCENT_SKY);
        lblStudentBadge.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(new Color(0x33, 0x41, 0x55), 1, true),
                new EmptyBorder(6, 14, 6, 14)));

        JButton btnRefresh = StudentTheme.createSecondaryButton("Làm mới đề");
        btnRefresh.addActionListener(e -> tcpClient.sendCommand("REQ_QUIZ_LIST"));

        JButton btnLogout = StudentTheme.createPrimaryButton("Đăng xuất", StudentTheme.RED);
        btnLogout.addActionListener(e -> handleLogout());

        rightBox.add(lblStudentBadge);
        rightBox.add(btnRefresh);
        rightBox.add(btnLogout);
        north.add(rightBox, BorderLayout.EAST);

        // CENTER — Card container wrapping Quiz List
        JPanel centerWrapper = new JPanel(new BorderLayout());
        centerWrapper.setBackground(StudentTheme.BG_LIGHT);
        centerWrapper.setBorder(new EmptyBorder(24, 48, 20, 48));

        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(StudentTheme.BORDER_LIGHT, 1, true),
                new EmptyBorder(20, 24, 20, 24)));

        JLabel listTitle = new JLabel("Danh sách đề thi hiện có");
        listTitle.setFont(StudentTheme.FONT_SUBTITLE);
        listTitle.setForeground(StudentTheme.TEXT_DARK);
        card.add(listTitle, BorderLayout.NORTH);

        listModel = new DefaultListModel<>();
        listModel.addElement("Đang tải danh sách bài thi từ máy chủ...");
        quizList = new JList<>(listModel);
        quizList.setFont(StudentTheme.FONT_BASE);
        quizList.setFixedCellHeight(54);
        quizList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        quizList.setSelectionBackground(StudentTheme.PRIMARY_BLUE);
        quizList.setSelectionForeground(Color.WHITE);
        quizList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                JLabel lbl = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                lbl.setBorder(new EmptyBorder(10, 16, 10, 16));
                String text = String.valueOf(value);
                if (quizzesData == null || quizzesData.isEmpty()) {
                    lbl.setFont(StudentTheme.FONT_BASE.deriveFont(Font.ITALIC));
                    lbl.setForeground(isSelected ? Color.WHITE : StudentTheme.TEXT_MUTED);
                } else {
                    lbl.setFont(StudentTheme.FONT_BOLD.deriveFont(15f));
                    if (!isSelected) {
                        lbl.setBackground(index % 2 == 0 ? Color.WHITE : new Color(0xF8, 0xFA, 0xFC));
                        lbl.setForeground(StudentTheme.TEXT_DARK);
                    }
                }
                return lbl;
            }
        });

        JScrollPane scroll = new JScrollPane(quizList);
        scroll.setBorder(new LineBorder(new Color(0xE2, 0xE8, 0xF0), 1));
        card.add(scroll, BorderLayout.CENTER);

        JButton btnStart = StudentTheme.createPrimaryButton("BẮT ĐẦU LÀM BÀI THI  →", StudentTheme.GREEN);
        btnStart.setFont(StudentTheme.FONT_SUBTITLE);
        btnStart.addActionListener(e -> startSelectedQuiz());

        quizList.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                if (evt.getClickCount() == 2) {
                    startSelectedQuiz();
                }
            }
        });

        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 4));
        actionRow.setOpaque(false);
        actionRow.add(btnStart);
        card.add(actionRow, BorderLayout.SOUTH);

        centerWrapper.add(card, BorderLayout.CENTER);

        // SOUTH — Status Bar
        lblStatus = new JLabel("Đang đồng bộ dữ liệu đề thi...", SwingConstants.LEFT);
        lblStatus.setOpaque(true);
        lblStatus.setBackground(Color.WHITE);
        lblStatus.setForeground(StudentTheme.TEXT_MUTED);
        lblStatus.setFont(StudentTheme.FONT_SMALL);
        lblStatus.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, StudentTheme.BORDER_LIGHT),
                new EmptyBorder(7, 28, 7, 28)));

        setLayout(new BorderLayout());
        add(north, BorderLayout.NORTH);
        add(centerWrapper, BorderLayout.CENTER);
        add(lblStatus, BorderLayout.SOUTH);

        tcpClient.setMessageListener(this::handleServerMessage);
        tcpClient.sendCommand("REQ_QUIZ_LIST");

        setVisible(true);
    }

    private void startSelectedQuiz() {
        int idx = quizList.getSelectedIndex();
        if (quizzesData == null || quizzesData.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Hiện chưa có đề thi nào để bắt đầu!", "Thông báo",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (idx < 0 || idx >= quizzesData.size()) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn 1 đề thi trong danh sách!", "Thông báo",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        Map<String, Object> quiz = quizzesData.get(idx);
        String quizId = String.valueOf(quiz.get("id"));

        this.dispose();
        TakeQuizFrame tq = new TakeQuizFrame(quizId, studentId, tcpClient);
        tq.setVisible(true);
    }

    private void handleServerMessage(String message) {
        if (message.startsWith("RES_QUIZ_LIST:")) {
            String json = message.substring("RES_QUIZ_LIST:".length());
            SwingUtilities.invokeLater(() -> updateQuizList(json));
        }
    }

    @SuppressWarnings("unchecked")
    private void updateQuizList(String json) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            quizzesData = mapper.readValue(json, List.class);
            listModel.clear();

            if (quizzesData.isEmpty()) {
                listModel.addElement("Hiện chưa có đề thi nào được mở trên hệ thống.");
            } else {
                for (int i = 0; i < quizzesData.size(); i++) {
                    Map<String, Object> quiz = quizzesData.get(i);
                    String name = String.valueOf(quiz.get("name"));
                    Object tl = quiz.get("timeLimit");
                    List<?> data = (List<?>) quiz.get("data");
                    int soCau = data != null ? data.size() : 0;
                    listModel.addElement(String.format("Đề %d:  %s     •     Thời gian: %s phút     •     Số lượng: %d câu hỏi",
                            i + 1, name, tl, soCau));
                }
                quizList.setSelectedIndex(0);
            }

            setTitle("Phòng chờ - LAN Monitor (" + quizzesData.size() + " bài thi)");
            lblStatus.setText("Đã tải thành công " + quizzesData.size() + " đề thi (Nhấp đúp vào đề thi hoặc bấm nút để làm bài)");
        } catch (Exception e) {
            listModel.clear();
            listModel.addElement("Lỗi đọc danh sách đề thi: " + e.getMessage());
            lblStatus.setText("Lỗi đồng bộ dữ liệu");
        }
    }

    private void handleLogout() {
        LoginFrame.stopLanClientBackground();
        new Thread(() -> {
            try {
                if (tcpClient != null) {
                    tcpClient.disconnect();
                }
            } catch (Exception ignored) {
            }
        }).start();
        dispose();
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }

    private void handleExit() {
        LoginFrame.stopLanClientBackground();
        dispose();
        new Thread(() -> {
            try {
                if (tcpClient != null) {
                    tcpClient.disconnect();
                }
            } catch (Exception ignored) {
            }
            System.exit(0);
        }).start();
    }
}
