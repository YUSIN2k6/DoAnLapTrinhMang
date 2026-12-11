package com.vku.lanmonitor.admin.ui;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vku.lanmonitor.admin.net.AdminTcpClient;
import com.vku.lanmonitor.admin.ui.theme.LanMonitorTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class QuizEditDialog extends JDialog {
    private final AdminTcpClient tcpClient;
    private final Map<String, Object> existingQuiz;
    private final JTextField txtName;
    private final JTextField txtTimeLimit;
    private final JTextArea txtJson;
    private final JCheckBox chkRandom;
    private final JLabel lblStatus;

    public QuizEditDialog(JFrame parent, AdminTcpClient tcpClient, Map<String, Object> existingQuiz) {
        super(parent, existingQuiz == null ? "Tạo đề thi mới" : "Chỉnh sửa đề thi", true);
        this.tcpClient = tcpClient;
        this.existingQuiz = existingQuiz;

        setSize(820, 680);
        setLocationRelativeTo(parent);
        setLayout(new BorderLayout());
        getContentPane().setBackground(LanMonitorTheme.LIGHT_BG);

        // Top Form Panel
        JPanel formPanel = new JPanel(new BorderLayout(10, 10));
        formPanel.setBackground(LanMonitorTheme.LIGHT_BG);
        formPanel.setBorder(new EmptyBorder(16, 20, 8, 20));

        JPanel pName = new JPanel(new BorderLayout(6, 4));
        pName.setOpaque(false);
        JLabel lblName = new JLabel("Tên đề thi:");
        lblName.setFont(LanMonitorTheme.FONT_BOLD);
        pName.add(lblName, BorderLayout.NORTH);
        txtName = new JTextField(existingQuiz != null ? String.valueOf(existingQuiz.get("name")) : "");
        txtName.setFont(LanMonitorTheme.FONT_BASE);
        pName.add(txtName, BorderLayout.CENTER);
        formPanel.add(pName, BorderLayout.NORTH);

        JPanel pOptions = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 4));
        pOptions.setOpaque(false);
        JLabel lblTime = new JLabel("Thời gian làm bài (phút):  ");
        lblTime.setFont(LanMonitorTheme.FONT_BOLD);
        pOptions.add(lblTime);

        txtTimeLimit = new JTextField(6);
        txtTimeLimit.setFont(LanMonitorTheme.FONT_BASE);
        if (existingQuiz != null && existingQuiz.get("timeLimit") instanceof Number) {
            txtTimeLimit.setText(String.valueOf(((Number) existingQuiz.get("timeLimit")).intValue()));
        } else {
            txtTimeLimit.setText("15");
        }
        pOptions.add(txtTimeLimit);
        pOptions.add(Box.createHorizontalStrut(24));

        chkRandom = new JCheckBox("Xáo trộn thứ tự câu hỏi khi thi");
        chkRandom.setFont(LanMonitorTheme.FONT_BASE);
        chkRandom.setOpaque(false);
        if (existingQuiz != null && Boolean.TRUE.equals(existingQuiz.get("isRandom"))) {
            chkRandom.setSelected(true);
        }
        pOptions.add(chkRandom);
        formPanel.add(pOptions, BorderLayout.CENTER);

        lblStatus = new JLabel(" ");
        lblStatus.setFont(LanMonitorTheme.FONT_BOLD);
        lblStatus.setForeground(LanMonitorTheme.RED_BTN);
        formPanel.add(lblStatus, BorderLayout.SOUTH);

        add(formPanel, BorderLayout.NORTH);

        // Center JSON Editor Panel
        JPanel pJson = new JPanel(new BorderLayout(6, 6));
        pJson.setBackground(LanMonitorTheme.LIGHT_BG);
        pJson.setBorder(new EmptyBorder(0, 20, 10, 20));
        JLabel lblJson = new JLabel("Danh sách câu hỏi trắc nghiệm (Định dạng JSON):");
        lblJson.setFont(LanMonitorTheme.FONT_BOLD);
        pJson.add(lblJson, BorderLayout.NORTH);

        txtJson = new JTextArea();
        txtJson.setFont(LanMonitorTheme.FONT_MONO);
        txtJson.setLineWrap(false);
        txtJson.setMargin(new Insets(10, 12, 10, 12));
        if (existingQuiz != null && existingQuiz.get("data") != null) {
            try {
                ObjectMapper mapper = new ObjectMapper();
                txtJson.setText(mapper.writerWithDefaultPrettyPrinter()
                        .writeValueAsString(existingQuiz.get("data")));
            } catch (Exception e) {
                txtJson.setText("");
            }
        } else {
            txtJson.setText("[\n  {\n    \"question\": \"Giao thức TCP hoạt động ở tầng nào trong mô hình TCP/IP?\",\n    \"options\": {\n      \"A\": \"Tầng Giao vận (Transport)\",\n      \"B\": \"Tầng Ứng dụng (Application)\",\n      \"C\": \"Tầng Mạng (Internet)\",\n      \"D\": \"Tầng Liên kết dữ liệu\"\n    },\n    \"correctAnswer\": \"A\",\n    \"explanation\": \"TCP là giao thức hướng kết nối tại tầng Giao vận.\"\n  }\n]");
        }
        txtJson.setCaretPosition(0);

        JScrollPane scroll = new JScrollPane(txtJson);
        scroll.setBorder(BorderFactory.createLineBorder(LanMonitorTheme.LIGHT_CONTENT));
        pJson.add(scroll, BorderLayout.CENTER);
        add(pJson, BorderLayout.CENTER);

        // Bottom Buttons
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 12));
        south.setBackground(Color.WHITE);
        south.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, LanMonitorTheme.LIGHT_CONTENT));

        JButton btnCancel = LanMonitorTheme.createSecondaryButton("Hủy bỏ");
        JButton btnSave = LanMonitorTheme.createPrimaryButton("Lưu đề thi", LanMonitorTheme.GREEN_BTN);

        btnSave.addActionListener(e -> handleSave());
        btnCancel.addActionListener(e -> dispose());

        south.add(btnCancel);
        south.add(btnSave);
        add(south, BorderLayout.SOUTH);
    }

    private void handleSave() {
        String name = txtName.getText().trim();
        if (name.isEmpty()) {
            lblStatus.setText("Vui lòng nhập tên đề thi!");
            txtName.requestFocus();
            return;
        }
        int timeLimit;
        try {
            timeLimit = Integer.parseInt(txtTimeLimit.getText().trim());
            if (timeLimit <= 0) throw new NumberFormatException();
        } catch (Exception e) {
            lblStatus.setText("Thời gian làm bài phải là số nguyên dương!");
            txtTimeLimit.requestFocus();
            return;
        }
        try {
            ObjectMapper mapper = new ObjectMapper();
            Object data = mapper.readValue(txtJson.getText(), Object.class);
            if (!(data instanceof List) || ((List<?>) data).isEmpty()) {
                lblStatus.setText("Nội dung JSON phải là danh sách chứa ít nhất 1 câu hỏi!");
                return;
            }

            Map<String, Object> quiz = new HashMap<>();
            if (existingQuiz != null) {
                quiz.put("id", existingQuiz.get("id"));
            } else {
                quiz.put("id", System.currentTimeMillis());
            }
            quiz.put("name", name);
            quiz.put("timeLimit", timeLimit);
            quiz.put("isRandom", chkRandom.isSelected());
            quiz.put("data", data);
            quiz.put("isValid", true);
            quiz.put("images", existingQuiz != null ? existingQuiz.get("images") : new ArrayList<>());

            String json = mapper.writeValueAsString(quiz);
            tcpClient.sendCommand("SAVE_QUIZ:" + json);
            dispose();
        } catch (Exception e) {
            lblStatus.setText("Cấu trúc JSON không hợp lệ: " + e.getMessage());
        }
    }
}
