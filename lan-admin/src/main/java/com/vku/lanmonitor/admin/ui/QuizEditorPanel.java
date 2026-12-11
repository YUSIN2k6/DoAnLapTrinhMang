package com.vku.lanmonitor.admin.ui;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vku.lanmonitor.admin.net.AdminMessageDispatcher;
import com.vku.lanmonitor.admin.net.AdminTcpClient;
import com.vku.lanmonitor.admin.ui.theme.LanMonitorTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.util.List;
import java.util.Map;

/**
 * Quiz management panel with themed table and Vietnamese typography.
 */
public class QuizEditorPanel extends JPanel {

    private final AdminTcpClient tcpClient;
    private final JTable quizTable;
    private final DefaultTableModel tableModel;
    private final JLabel lblStatus;
    private List<Map<String, Object>> quizzesData;

    public QuizEditorPanel(AdminTcpClient tcpClient, AdminMessageDispatcher dispatcher) {
        this.tcpClient = tcpClient;
        setLayout(new BorderLayout(10, 10));
        setBackground(LanMonitorTheme.LIGHT_BG);
        setBorder(new EmptyBorder(14, 16, 14, 16));

        JPanel north = new JPanel(new BorderLayout());
        north.setOpaque(false);

        JLabel lblTitle = new JLabel("Quản lý ngân hàng đề thi");
        lblTitle.setFont(LanMonitorTheme.FONT_TITLE);
        lblTitle.setForeground(new Color(0x0F, 0x17, 0x2A));
        north.add(lblTitle, BorderLayout.WEST);

        JPanel btnGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btnGroup.setOpaque(false);
        JButton btnCreate = LanMonitorTheme.createPrimaryButton("+ Tạo đề mới", LanMonitorTheme.GREEN_BTN);
        JButton btnEdit = LanMonitorTheme.createPrimaryButton("Sửa đề thi", LanMonitorTheme.BLUE_BTN);
        JButton btnDelete = LanMonitorTheme.createPrimaryButton("Xóa đề", LanMonitorTheme.RED_BTN);
        JButton btnRefresh = LanMonitorTheme.createSecondaryButton("Làm mới");

        btnGroup.add(btnCreate);
        btnGroup.add(btnEdit);
        btnGroup.add(btnDelete);
        btnGroup.add(btnRefresh);
        north.add(btnGroup, BorderLayout.EAST);
        add(north, BorderLayout.NORTH);

        String[] columns = {"Mã đề (ID)", "Tên đề thi", "Thời gian (phút)", "Số câu hỏi", "Trạng thái"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        quizTable = new JTable(tableModel);
        quizTable.setFont(LanMonitorTheme.FONT_BASE);
        quizTable.setRowHeight(38);
        quizTable.setFillsViewportHeight(true);
        quizTable.setBackground(Color.WHITE);
        quizTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        quizTable.setGridColor(new Color(0xE2, 0xE8, 0xF0));
        quizTable.setShowVerticalLines(false);

        JTableHeader header = quizTable.getTableHeader();
        header.setPreferredSize(new Dimension(0, 40));
        header.setReorderingAllowed(false);
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
                lbl.setBackground(new Color(0x1E, 0x29, 0x3B));
                lbl.setForeground(Color.WHITE);
                lbl.setFont(LanMonitorTheme.FONT_BOLD);
                lbl.setHorizontalAlignment(col >= 2 ? SwingConstants.CENTER : SwingConstants.LEFT);
                lbl.setBorder(new EmptyBorder(8, 12, 8, 12));
                return lbl;
            }
        });

        quizTable.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
                lbl.setBorder(new EmptyBorder(6, 12, 6, 12));
                lbl.setHorizontalAlignment(col >= 2 ? SwingConstants.CENTER : SwingConstants.LEFT);
                if (isSelected) {
                    lbl.setBackground(LanMonitorTheme.PURPLE_HEADER);
                    lbl.setForeground(Color.WHITE);
                    lbl.setFont(LanMonitorTheme.FONT_BOLD);
                } else {
                    lbl.setBackground(row % 2 == 0 ? Color.WHITE : new Color(0xF8, 0xFA, 0xFC));
                    if (col == 4) {
                        String text = String.valueOf(value);
                        lbl.setFont(LanMonitorTheme.FONT_BOLD);
                        lbl.setForeground(text.contains("Hợp lệ") ? LanMonitorTheme.GREEN_BTN : LanMonitorTheme.RED_BTN);
                    } else {
                        lbl.setFont(col == 1 ? LanMonitorTheme.FONT_BOLD : LanMonitorTheme.FONT_BASE);
                        lbl.setForeground(new Color(0x0F, 0x17, 0x2A));
                    }
                }
                return lbl;
            }
        });

        quizTable.getColumnModel().getColumn(0).setPreferredWidth(160);
        quizTable.getColumnModel().getColumn(1).setPreferredWidth(420);
        quizTable.getColumnModel().getColumn(2).setPreferredWidth(140);
        quizTable.getColumnModel().getColumn(3).setPreferredWidth(120);
        quizTable.getColumnModel().getColumn(4).setPreferredWidth(140);

        quizTable.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                if (evt.getClickCount() == 2) {
                    btnEdit.doClick();
                }
            }
        });

        JScrollPane scroll = new JScrollPane(quizTable);
        scroll.setBorder(BorderFactory.createLineBorder(LanMonitorTheme.LIGHT_CONTENT));
        scroll.getViewport().setBackground(Color.WHITE);
        add(scroll, BorderLayout.CENTER);

        lblStatus = new JLabel("Đang tải danh sách đề thi...");
        lblStatus.setForeground(LanMonitorTheme.TEXT_MUTED);
        lblStatus.setFont(LanMonitorTheme.FONT_SMALL);
        lblStatus.setBorder(new EmptyBorder(4, 4, 0, 4));
        add(lblStatus, BorderLayout.SOUTH);

        btnCreate.addActionListener(e -> openQuizDialog(null));
        btnEdit.addActionListener(e -> {
            int row = quizTable.getSelectedRow();
            if (row < 0) {
                JOptionPane.showMessageDialog(this, "Vui lòng chọn 1 đề thi để chỉnh sửa!");
                return;
            }
            if (quizzesData == null || row >= quizzesData.size()) return;
            openQuizDialog(quizzesData.get(row));
        });
        btnDelete.addActionListener(e -> deleteSelectedQuiz());
        btnRefresh.addActionListener(e -> tcpClient.sendCommand("REQ_QUIZ_ALL"));

        dispatcher.addHandler(this::handleServerMessage);

        tcpClient.sendCommand("REQ_QUIZ_ALL");
    }

    private void handleServerMessage(String message) {
        if (message.startsWith("RES_QUIZ_ALL:")) {
            String json = message.substring("RES_QUIZ_ALL:".length());
            SwingUtilities.invokeLater(() -> updateQuizTable(json));
        } else if (message.startsWith("SAVE_QUIZ_OK")) {
            SwingUtilities.invokeLater(() -> {
                lblStatus.setForeground(LanMonitorTheme.GREEN_BTN);
                lblStatus.setText("✔ Đã lưu đề thi thành công!");
                tcpClient.sendCommand("REQ_QUIZ_ALL");
            });
        } else if (message.startsWith("SAVE_QUIZ_FAIL")) {
            SwingUtilities.invokeLater(() ->
                    JOptionPane.showMessageDialog(this, "Lỗi lưu đề thi: " + message.substring(14)));
        } else if (message.startsWith("DELETE_QUIZ_OK")) {
            SwingUtilities.invokeLater(() -> {
                lblStatus.setForeground(LanMonitorTheme.GREEN_BTN);
                lblStatus.setText("✔ Đã xóa đề thi thành công!");
                tcpClient.sendCommand("REQ_QUIZ_ALL");
            });
        } else if (message.startsWith("DELETE_QUIZ_FAIL")) {
            SwingUtilities.invokeLater(() ->
                    JOptionPane.showMessageDialog(this, "Lỗi xóa đề thi: " + message.substring(16)));
        }
    }

    @SuppressWarnings("unchecked")
    private void updateQuizTable(String json) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            quizzesData = mapper.readValue(json, List.class);
            tableModel.setRowCount(0);
            for (Map<String, Object> quiz : quizzesData) {
                String id = String.valueOf(quiz.get("id"));
                String name = String.valueOf(quiz.get("name"));
                Object tlObj = quiz.get("timeLimit");
                int timeLimit = tlObj instanceof Number ? ((Number) tlObj).intValue() : 0;
                List<?> data = (List<?>) quiz.get("data");
                int soCau = data != null ? data.size() : 0;
                Boolean valid = (Boolean) quiz.get("isValid");
                String status = Boolean.TRUE.equals(valid) ? "● Hợp lệ" : "✖ Lỗi dữ liệu";
                tableModel.addRow(new Object[]{id, name, timeLimit + " phút", soCau + " câu", status});
            }
            if (!lblStatus.getText().startsWith("✔")) {
                lblStatus.setForeground(LanMonitorTheme.TEXT_MUTED);
                lblStatus.setText("Tổng cộng: " + quizzesData.size() + " đề thi trong hệ thống (Nhấp đúp vào dòng để sửa)");
            }
        } catch (Exception e) {
            lblStatus.setForeground(LanMonitorTheme.RED_BTN);
            lblStatus.setText("Lỗi đọc dữ liệu: " + e.getMessage());
        }
    }

    private void deleteSelectedQuiz() {
        int row = quizTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Vui lòng chọn 1 đề thi để xóa!");
            return;
        }
        if (quizzesData == null || row >= quizzesData.size()) return;
        String id = String.valueOf(quizzesData.get(row).get("id"));
        String name = String.valueOf(quizzesData.get(row).get("name"));
        int c = JOptionPane.showConfirmDialog(this,
                "Bạn có chắc chắn muốn xóa đề thi \"" + name + "\"?",
                "Xác nhận xóa đề thi", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (c == JOptionPane.YES_OPTION) {
            tcpClient.sendCommand("DELETE_QUIZ:" + id);
        }
    }

    private void openQuizDialog(Map<String, Object> existingQuiz) {
        QuizEditDialog dialog = new QuizEditDialog(
                (JFrame) SwingUtilities.getWindowAncestor(this),
                tcpClient, existingQuiz);
        dialog.setVisible(true);
    }
}
