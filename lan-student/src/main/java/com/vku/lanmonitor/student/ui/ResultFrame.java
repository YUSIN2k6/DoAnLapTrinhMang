package com.vku.lanmonitor.student.ui;

import com.vku.lanmonitor.student.net.StudentTcpClient;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.*;
import java.util.List;

public class ResultFrame extends JFrame {
    private final String studentId;
    private final StudentTcpClient tcpClient;
    private final String quizName;
    private final List<Map<String, Object>> questions;
    private final List<String> userAnswers;
    private final long timeSpentSeconds;

    public ResultFrame(String studentId, StudentTcpClient tcpClient,
                       String quizName, List<Map<String, Object>> questions,
                       List<String> userAnswers, long timeSpentSeconds) {
        super("Kết quả bài thi - LAN Monitor");
        this.studentId = studentId;
        this.tcpClient = tcpClient;
        this.quizName = quizName;
        this.questions = questions != null ? questions : new ArrayList<>();
        this.userAnswers = userAnswers != null ? userAnswers : new ArrayList<>();
        this.timeSpentSeconds = timeSpentSeconds;

        initComponents();
    }

    private void initComponents() {
        setSize(1050, 760);
        setMinimumSize(new Dimension(850, 600));
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setLocationRelativeTo(null);
        setExtendedState(JFrame.MAXIMIZED_BOTH);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                goBackToHome();
            }
        });

        setLayout(new BorderLayout());
        getContentPane().setBackground(StudentTheme.BG_LIGHT);

        // NORTH: Dark Header
        JPanel northPanel = new JPanel(new BorderLayout());
        northPanel.setBackground(StudentTheme.DARK_NAVY);
        northPanel.setBorder(new EmptyBorder(14, 28, 14, 28));

        JLabel lblHeader = new JLabel("KẾT QUẢ BÀI THI: " + quizName.toUpperCase());
        lblHeader.setFont(StudentTheme.FONT_TITLE.deriveFont(20f));
        lblHeader.setForeground(Color.WHITE);
        northPanel.add(lblHeader, BorderLayout.WEST);

        JLabel lblCandidate = new JLabel("Thí sinh: " + studentId);
        lblCandidate.setFont(StudentTheme.FONT_BOLD);
        lblCandidate.setForeground(StudentTheme.ACCENT_SKY);
        northPanel.add(lblCandidate, BorderLayout.EAST);
        add(northPanel, BorderLayout.NORTH);

        // Score calculation
        int totalQuestions = questions.size();
        int correctCount = 0;
        for (int i = 0; i < totalQuestions; i++) {
            String correct = String.valueOf(questions.get(i).get("correctAnswer"));
            String userAns = i < userAnswers.size() ? userAnswers.get(i) : null;
            if (correct.equalsIgnoreCase(userAns)) {
                correctCount++;
            }
        }
        double score = totalQuestions > 0 ? (correctCount * 10.0) / totalQuestions : 0.0;
        String scoreText = String.format("%.2f / 10", score);

        long min = timeSpentSeconds / 60;
        long sec = timeSpentSeconds % 60;
        String timeText = min + " phút " + sec + " giây";

        // CENTER: Summary Cards + Detailed Review
        JPanel centerContainer = new JPanel(new BorderLayout(0, 16));
        centerContainer.setBackground(StudentTheme.BG_LIGHT);
        centerContainer.setBorder(new EmptyBorder(20, 36, 16, 36));

        JPanel summaryRow = new JPanel(new GridLayout(1, 3, 16, 0));
        summaryRow.setOpaque(false);
        summaryRow.add(createMetricCard("ĐIỂM SỐ ĐẠT ĐƯỢC", scoreText,
                score >= 5.0 ? StudentTheme.GREEN : StudentTheme.RED));
        summaryRow.add(createMetricCard("SỐ CÂU TRẢ LỜI ĐÚNG",
                correctCount + " / " + totalQuestions + " câu", StudentTheme.PRIMARY_BLUE));
        summaryRow.add(createMetricCard("THỜI GIAN HOÀN THÀNH", timeText, StudentTheme.TEXT_DARK));

        centerContainer.add(summaryRow, BorderLayout.NORTH);

        JPanel detailsPanel = new JPanel();
        detailsPanel.setLayout(new BoxLayout(detailsPanel, BoxLayout.Y_AXIS));
        detailsPanel.setBackground(Color.WHITE);
        detailsPanel.setBorder(new EmptyBorder(16, 18, 16, 18));

        for (int i = 0; i < totalQuestions; i++) {
            Map<String, Object> q = questions.get(i);
            String userAns = i < userAnswers.size() ? userAnswers.get(i) : null;
            detailsPanel.add(createQuestionResultCard(i + 1, q, userAns));
            detailsPanel.add(Box.createVerticalStrut(12));
        }

        JScrollPane scrollPane = new JScrollPane(detailsPanel);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.setBorder(new LineBorder(StudentTheme.BORDER_LIGHT, 1, true));
        centerContainer.add(scrollPane, BorderLayout.CENTER);

        add(centerContainer, BorderLayout.CENTER);

        // SOUTH: Footer Action
        JPanel southPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 12));
        southPanel.setBackground(Color.WHITE);
        southPanel.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, StudentTheme.BORDER_LIGHT));
        JButton btnBack = StudentTheme.createPrimaryButton("←  Quay lại phòng chờ danh sách bài thi", StudentTheme.PRIMARY_BLUE);
        btnBack.addActionListener(e -> goBackToHome());
        southPanel.add(btnBack);
        add(southPanel, BorderLayout.SOUTH);
    }

    private JPanel createMetricCard(String label, String value, Color valueColor) {
        JPanel card = new JPanel(new GridLayout(2, 1, 0, 4));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(StudentTheme.BORDER_LIGHT, 1, true),
                new EmptyBorder(14, 20, 14, 20)));
        JLabel lblTitle = new JLabel(label);
        lblTitle.setFont(StudentTheme.FONT_SMALL.deriveFont(Font.BOLD));
        lblTitle.setForeground(StudentTheme.TEXT_MUTED);

        JLabel lblVal = new JLabel(value);
        lblVal.setFont(StudentTheme.FONT_TITLE);
        lblVal.setForeground(valueColor);

        card.add(lblTitle);
        card.add(lblVal);
        return card;
    }

    @SuppressWarnings("unchecked")
    private JPanel createQuestionResultCard(int qIndex, Map<String, Object> q, String userAns) {
        String questionText = escapeHtml(String.valueOf(q.get("question")));
        String correctAnswer = String.valueOf(q.get("correctAnswer"));
        boolean isCorrect = correctAnswer.equalsIgnoreCase(userAns);

        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(new Color(0xF8, 0xFA, 0xFC));
        Color accent = isCorrect ? StudentTheme.GREEN : StudentTheme.RED;
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 5, 1, 1, accent),
                new EmptyBorder(12, 16, 12, 16)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);

        String badge = isCorrect ? "✔ ĐÚNG" : (userAns == null ? "✖ BỎ TRỐNG" : "✖ SAI");
        JLabel lblQ = new JLabel("<html><body style='width: 780px;'><b>Câu " + qIndex + " [" + badge + "]:</b>  "
                + questionText + "</body></html>");
        lblQ.setFont(StudentTheme.FONT_BASE.deriveFont(15f));
        lblQ.setForeground(StudentTheme.TEXT_DARK);
        lblQ.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(lblQ);
        card.add(Box.createVerticalStrut(8));

        Object optObj = q.get("options");
        if (optObj instanceof Map) {
            Map<String, String> options = (Map<String, String>) optObj;
            List<String> keys = new ArrayList<>(options.keySet());
            Collections.sort(keys);

            for (String key : keys) {
                String optText = escapeHtml(String.valueOf(options.get(key)));
                JLabel lblOpt;
                if (key.equalsIgnoreCase(correctAnswer)) {
                    lblOpt = new JLabel("  ✔ [Đáp án đúng]  " + key + ". " + optText);
                    lblOpt.setForeground(StudentTheme.GREEN);
                    lblOpt.setFont(StudentTheme.FONT_BOLD);
                } else if (key.equalsIgnoreCase(userAns)) {
                    lblOpt = new JLabel("  ✖ [Bạn chọn]  " + key + ". " + optText);
                    lblOpt.setForeground(StudentTheme.RED);
                    lblOpt.setFont(StudentTheme.FONT_BOLD);
                } else {
                    lblOpt = new JLabel("      " + key + ". " + optText);
                    lblOpt.setForeground(StudentTheme.TEXT_MUTED);
                    lblOpt.setFont(StudentTheme.FONT_BASE);
                }
                lblOpt.setAlignmentX(Component.LEFT_ALIGNMENT);
                card.add(lblOpt);
                card.add(Box.createVerticalStrut(4));
            }
        }

        Object explanation = q.get("explanation");
        if (explanation != null && !String.valueOf(explanation).isBlank() && !"null".equals(String.valueOf(explanation))) {
            card.add(Box.createVerticalStrut(6));
            JLabel lblExp = new JLabel("<html><body style='width: 760px;'><i>Giải thích: "
                    + escapeHtml(String.valueOf(explanation)) + "</i></body></html>");
            lblExp.setFont(StudentTheme.FONT_SMALL);
            lblExp.setForeground(StudentTheme.PRIMARY_BLUE);
            lblExp.setAlignmentX(Component.LEFT_ALIGNMENT);
            card.add(lblExp);
        }

        return card;
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void goBackToHome() {
        dispose();
        SwingUtilities.invokeLater(() -> new StudentHomeFrame(studentId, tcpClient).setVisible(true));
    }
}
