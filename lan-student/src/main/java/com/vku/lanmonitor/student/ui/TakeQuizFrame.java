package com.vku.lanmonitor.student.ui;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vku.lanmonitor.student.net.StudentTcpClient;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;

public class TakeQuizFrame extends JFrame {
    private final String quizId;
    private final String studentId;
    private final StudentTcpClient tcpClient;
    private boolean submitted = false;

    private Map<String, Object> quizData;
    private List<Map<String, Object>> questions;
    private List<String> userAnswers;
    private int currentIndex = 0;
    private long startTime;
    private int timeLimitSeconds;

    private JLabel lblTitle;
    private JLabel lblTimer;
    private JPanel timerBadge;
    private JLabel lblWarningBanner;
    private JLabel lblQuestionNumber;
    private JLabel lblProgress;
    private JTextArea txtQuestion;
    private JPanel optionsPanel;
    private ButtonGroup optionsGroup;
    private JPanel navigationGrid;
    private JLabel lblStatus;
    private JButton btnPrev, btnNext, btnSubmit;
    private javax.swing.Timer timer;

    public TakeQuizFrame(String quizId, String studentId, StudentTcpClient sharedClient) {
        super("Làm bài thi - LAN Monitor");
        this.quizId = quizId;
        this.studentId = studentId;
        this.tcpClient = sharedClient;

        setupFrame();

        tcpClient.setMessageListener(this::handleServerMessage);
        tcpClient.sendCommand("REQ_QUIZ_DETAIL:" + quizId);

        setVisible(true);
    }

    private void setupFrame() {
        setSize(1150, 760);
        setMinimumSize(new Dimension(920, 620));
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setLocationRelativeTo(null);
        setExtendedState(JFrame.MAXIMIZED_BOTH);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                int c = JOptionPane.showConfirmDialog(TakeQuizFrame.this,
                        "Bạn đang trong quá trình làm bài!\nNếu thoát bây giờ, bài làm sẽ không được lưu. Bạn có chắc muốn thoát?",
                        "Xác nhận", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (c == JOptionPane.YES_OPTION) {
                    if (timer != null) {
                        timer.stop();
                    }
                    dispose();
                    SwingUtilities.invokeLater(() -> new StudentHomeFrame(studentId, tcpClient).setVisible(true));
                }
            }
        });

        setLayout(new BorderLayout());
        getContentPane().setBackground(StudentTheme.BG_LIGHT);

        // NORTH: Dark Header + Optional Warning Banner
        JPanel topWrapper = new JPanel(new BorderLayout());

        JPanel north = new JPanel(new BorderLayout());
        north.setBackground(StudentTheme.DARK_NAVY);
        north.setBorder(new EmptyBorder(12, 24, 12, 24));

        JPanel titleInfo = new JPanel(new GridLayout(2, 1, 0, 2));
        titleInfo.setOpaque(false);
        lblTitle = new JLabel("Đang tải đề thi...", SwingConstants.LEFT);
        lblTitle.setFont(StudentTheme.FONT_TITLE.deriveFont(19f));
        lblTitle.setForeground(Color.WHITE);
        JLabel lblCandidate = new JLabel("Thí sinh: " + studentId);
        lblCandidate.setFont(StudentTheme.FONT_SMALL);
        lblCandidate.setForeground(StudentTheme.ACCENT_SKY);
        titleInfo.add(lblTitle);
        titleInfo.add(lblCandidate);

        timerBadge = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 6));
        timerBadge.setBackground(new Color(0x1E, 0x29, 0x3B));
        timerBadge.setBorder(new LineBorder(StudentTheme.ACCENT_SKY, 1, true));
        JLabel lblClockTag = new JLabel("THỜI GIAN CÒN LẠI:");
        lblClockTag.setFont(StudentTheme.FONT_SMALL.deriveFont(Font.BOLD));
        lblClockTag.setForeground(new Color(0xCB, 0xD5, 0xE1));
        lblTimer = new JLabel("00:00");
        lblTimer.setFont(StudentTheme.FONT_TIMER);
        lblTimer.setForeground(new Color(0x4A, 0xDE, 0x80));
        timerBadge.add(lblClockTag);
        timerBadge.add(lblTimer);

        north.add(titleInfo, BorderLayout.WEST);
        north.add(timerBadge, BorderLayout.EAST);
        topWrapper.add(north, BorderLayout.NORTH);

        lblWarningBanner = new JLabel("⚠ Lưu ý: Thời gian làm bài còn dưới 5 phút! Hãy kiểm tra kỹ các câu trả lời.", SwingConstants.CENTER);
        lblWarningBanner.setOpaque(true);
        lblWarningBanner.setBackground(new Color(0xFF, 0xED, 0xD5));
        lblWarningBanner.setForeground(new Color(0x9A, 0x34, 0x12));
        lblWarningBanner.setFont(StudentTheme.FONT_BOLD);
        lblWarningBanner.setBorder(new EmptyBorder(6, 16, 6, 16));
        lblWarningBanner.setVisible(false);
        topWrapper.add(lblWarningBanner, BorderLayout.SOUTH);

        add(topWrapper, BorderLayout.NORTH);

        // CENTER: Question Card (LEFT) + Question Palette (RIGHT)
        JPanel centerPanel = new JPanel(new BorderLayout(16, 16));
        centerPanel.setBackground(StudentTheme.BG_LIGHT);
        centerPanel.setBorder(new EmptyBorder(18, 24, 14, 24));

        JPanel questionCard = new JPanel(new BorderLayout(0, 14));
        questionCard.setBackground(Color.WHITE);
        questionCard.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(StudentTheme.BORDER_LIGHT, 1, true),
                new EmptyBorder(20, 24, 20, 24)));

        JPanel qHeader = new JPanel(new BorderLayout());
        qHeader.setOpaque(false);
        lblQuestionNumber = new JLabel("Câu 1 / --");
        lblQuestionNumber.setFont(StudentTheme.FONT_SUBTITLE.deriveFont(17f));
        lblQuestionNumber.setForeground(StudentTheme.PRIMARY_BLUE);

        lblProgress = new JLabel("Đã trả lời: 0 / 0 câu");
        lblProgress.setFont(StudentTheme.FONT_BOLD);
        lblProgress.setForeground(StudentTheme.TEXT_MUTED);
        qHeader.add(lblQuestionNumber, BorderLayout.WEST);
        qHeader.add(lblProgress, BorderLayout.EAST);
        questionCard.add(qHeader, BorderLayout.NORTH);

        JPanel qBody = new JPanel(new BorderLayout(0, 16));
        qBody.setOpaque(false);

        txtQuestion = new JTextArea();
        txtQuestion.setLineWrap(true);
        txtQuestion.setWrapStyleWord(true);
        txtQuestion.setEditable(false);
        txtQuestion.setFont(new Font("Segoe UI", Font.BOLD, 16));
        txtQuestion.setForeground(StudentTheme.TEXT_DARK);
        txtQuestion.setBackground(new Color(0xF8, 0xFA, 0xFC));
        txtQuestion.setBorder(new EmptyBorder(14, 16, 14, 16));

        JScrollPane questionScroll = new JScrollPane(txtQuestion);
        questionScroll.setPreferredSize(new Dimension(600, 130));
        questionScroll.setBorder(new LineBorder(new Color(0xE2, 0xE8, 0xF0), 1, true));
        qBody.add(questionScroll, BorderLayout.NORTH);

        optionsPanel = new JPanel();
        optionsPanel.setLayout(new BoxLayout(optionsPanel, BoxLayout.Y_AXIS));
        optionsPanel.setBackground(Color.WHITE);

        JScrollPane optionsScroll = new JScrollPane(optionsPanel);
        optionsScroll.setBorder(null);
        optionsScroll.getVerticalScrollBar().setUnitIncrement(14);
        qBody.add(optionsScroll, BorderLayout.CENTER);

        questionCard.add(qBody, BorderLayout.CENTER);

        // Navigation Buttons inside bottom of Question Card
        JPanel navBtnRow = new JPanel(new BorderLayout());
        navBtnRow.setOpaque(false);
        navBtnRow.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(0xE2, 0xE8, 0xF0)));

        JPanel leftRightBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 12));
        leftRightBtns.setOpaque(false);
        btnPrev = StudentTheme.createSecondaryButton("←  Câu trước");
        btnNext = StudentTheme.createPrimaryButton("Câu tiếp theo  →", StudentTheme.PRIMARY_BLUE);
        btnPrev.addActionListener(e -> showQuestion(currentIndex - 1));
        btnNext.addActionListener(e -> showQuestion(currentIndex + 1));
        leftRightBtns.add(btnPrev);
        leftRightBtns.add(btnNext);
        navBtnRow.add(leftRightBtns, BorderLayout.WEST);

        questionCard.add(navBtnRow, BorderLayout.SOUTH);

        // RIGHT: Question Palette Card
        JPanel navCard = new JPanel(new BorderLayout(0, 12));
        navCard.setBackground(Color.WHITE);
        navCard.setPreferredSize(new Dimension(275, 0));
        navCard.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(StudentTheme.BORDER_LIGHT, 1, true),
                new EmptyBorder(16, 16, 16, 16)));

        JLabel navTitle = new JLabel("Danh sách câu hỏi");
        navTitle.setFont(StudentTheme.FONT_SUBTITLE);
        navTitle.setForeground(StudentTheme.TEXT_DARK);
        navCard.add(navTitle, BorderLayout.NORTH);

        navigationGrid = new JPanel(new GridLayout(0, 5, 6, 6));
        navigationGrid.setOpaque(false);

        JPanel gridAnchor = new JPanel(new BorderLayout());
        gridAnchor.setBackground(Color.WHITE);
        gridAnchor.add(navigationGrid, BorderLayout.NORTH);

        JScrollPane navScroll = new JScrollPane(gridAnchor);
        navScroll.setBorder(null);
        navScroll.getVerticalScrollBar().setUnitIncrement(12);
        navCard.add(navScroll, BorderLayout.CENTER);

        // Legend + Submit button at bottom of Palette
        JPanel paletteSouth = new JPanel(new BorderLayout(0, 12));
        paletteSouth.setOpaque(false);

        JPanel legend = new JPanel(new GridLayout(3, 1, 2, 4));
        legend.setOpaque(false);
        legend.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 1, 0, new Color(0xE2, 0xE8, 0xF0)),
                new EmptyBorder(8, 2, 8, 2)));
        legend.add(createLegendItem(StudentTheme.GREEN, "Đã chọn đáp án"));
        legend.add(createLegendItem(StudentTheme.PRIMARY_BLUE, "Câu đang xem"));
        legend.add(createLegendItem(new Color(0xCBD5E1), "Chưa trả lời"));

        btnSubmit = StudentTheme.createPrimaryButton("NỘP BÀI THI", StudentTheme.GREEN);
        btnSubmit.setFont(StudentTheme.FONT_SUBTITLE);
        btnSubmit.addActionListener(e -> confirmSubmit());

        paletteSouth.add(legend, BorderLayout.NORTH);
        paletteSouth.add(btnSubmit, BorderLayout.SOUTH);
        navCard.add(paletteSouth, BorderLayout.SOUTH);

        centerPanel.add(questionCard, BorderLayout.CENTER);
        centerPanel.add(navCard, BorderLayout.EAST);
        add(centerPanel, BorderLayout.CENTER);

        // SOUTH: Status Bar
        lblStatus = new JLabel("Đang tải nội dung câu hỏi...", SwingConstants.LEFT);
        lblStatus.setOpaque(true);
        lblStatus.setBackground(Color.WHITE);
        lblStatus.setForeground(StudentTheme.TEXT_MUTED);
        lblStatus.setFont(StudentTheme.FONT_SMALL);
        lblStatus.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, StudentTheme.BORDER_LIGHT),
                new EmptyBorder(6, 24, 6, 24)));
        add(lblStatus, BorderLayout.SOUTH);
    }

    private JPanel createLegendItem(Color dotColor, String text) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row.setOpaque(false);
        JPanel box = new JPanel();
        box.setBackground(dotColor);
        box.setPreferredSize(new Dimension(12, 12));
        JLabel lbl = new JLabel(text);
        lbl.setFont(StudentTheme.FONT_SMALL);
        lbl.setForeground(StudentTheme.TEXT_MUTED);
        row.add(box);
        row.add(lbl);
        return row;
    }

    private void handleServerMessage(String message) {
        if (message.startsWith("RES_QUIZ_DETAIL:")) {
            String json = message.substring("RES_QUIZ_DETAIL:".length());
            SwingUtilities.invokeLater(() -> loadQuizData(json));
        } else if (message.startsWith("SUBMIT_OK")) {
            SwingUtilities.invokeLater(() -> {
                if (timer != null) {
                    timer.stop();
                    timer = null;
                }
                long timeSpent = (System.currentTimeMillis() - startTime) / 1000;
                String quizName = quizData != null ? String.valueOf(quizData.get("name")) : "Bài thi";

                this.dispose();

                ResultFrame rf = new ResultFrame(
                        studentId, tcpClient, quizName,
                        questions, userAnswers, timeSpent);
                rf.setVisible(true);
            });
        } else if (message.startsWith("SUBMIT_FAIL")) {
            SwingUtilities.invokeLater(() -> {
                submitted = false;
                btnSubmit.setEnabled(true);
                lblStatus.setForeground(StudentTheme.RED);
                lblStatus.setText("Lỗi nộp bài: " + message.substring(11));
            });
        }
    }

    @SuppressWarnings("unchecked")
    private void loadQuizData(String json) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            quizData = mapper.readValue(json, Map.class);

            questions = (List<Map<String, Object>>) quizData.get("data");
            if (questions == null || questions.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Đề thi hiện chưa có câu hỏi nào!");
                dispose();
                new StudentHomeFrame(studentId, tcpClient).setVisible(true);
                return;
            }

            Boolean isRandom = (Boolean) quizData.get("isRandom");
            if (Boolean.TRUE.equals(isRandom)) {
                Collections.shuffle(questions);
            }

            int n = questions.size();
            userAnswers = new ArrayList<>(Collections.nCopies(n, null));

            Object tlObj = quizData.get("timeLimit");
            int timeLimit = tlObj instanceof Number ? ((Number) tlObj).intValue() : 15;
            timeLimitSeconds = timeLimit * 60;

            String quizName = String.valueOf(quizData.get("name"));
            lblTitle.setText("Bài thi: " + quizName);
            lblTimer.setText(String.format("%02d:00", timeLimit));

            buildNavigationGrid(n);

            currentIndex = 0;
            showQuestion(0);

            startTime = System.currentTimeMillis();
            startTimer();

            lblStatus.setText("Đang trong thời gian làm bài  •  Thời lượng: " + timeLimit + " phút  •  Tổng số: " + n + " câu hỏi");
        } catch (Exception e) {
            lblStatus.setForeground(StudentTheme.RED);
            lblStatus.setText("Lỗi tải đề thi: " + e.getMessage());
        }
    }

    private void buildNavigationGrid(int n) {
        navigationGrid.removeAll();
        for (int i = 0; i < n; i++) {
            final int idx = i;
            JButton btn = new JButton(String.valueOf(i + 1)) {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    boolean answered = userAnswers != null && idx < userAnswers.size() && userAnswers.get(idx) != null;
                    boolean current = (idx == currentIndex);

                    if (answered) {
                        g2.setColor(StudentTheme.GREEN);
                    } else if (current) {
                        g2.setColor(StudentTheme.BLUE_SOFT);
                    } else {
                        g2.setColor(new Color(0xF1, 0xF5, 0xF9));
                    }
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);

                    if (current) {
                        g2.setColor(StudentTheme.PRIMARY_BLUE);
                        g2.setStroke(new BasicStroke(2.2f));
                        g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 8, 8);
                    } else if (!answered) {
                        g2.setColor(StudentTheme.BORDER_LIGHT);
                        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                    }
                    g2.dispose();
                    super.paintComponent(g);
                }
            };
            btn.setPreferredSize(new Dimension(42, 38));
            btn.setFont(StudentTheme.FONT_BOLD.deriveFont(13f));
            btn.setFocusPainted(false);
            btn.setBorderPainted(false);
            btn.setContentAreaFilled(false);
            btn.setOpaque(false);
            btn.setMargin(new Insets(0, 0, 0, 0));
            btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            btn.addActionListener(e -> showQuestion(idx));
            navigationGrid.add(btn);
        }
        navigationGrid.revalidate();
        navigationGrid.repaint();
    }

    @SuppressWarnings("unchecked")
    private void showQuestion(int index) {
        if (questions == null || index < 0 || index >= questions.size()) {
            return;
        }
        currentIndex = index;
        Map<String, Object> q = questions.get(index);

        lblQuestionNumber.setText("Câu hỏi " + (index + 1) + " / " + questions.size());
        txtQuestion.setText(String.valueOf(q.get("question")));
        txtQuestion.setCaretPosition(0);

        optionsPanel.removeAll();

        Object optObj = q.get("options");
        if (optObj instanceof Map) {
            Map<String, String> options = (Map<String, String>) optObj;
            optionsGroup = new ButtonGroup();

            List<String> keys = new ArrayList<>(options.keySet());
            Collections.sort(keys);

            for (String key : keys) {
                String optText = escapeHtml(String.valueOf(options.get(key)));
                boolean selected = key.equals(userAnswers.get(index));

                JPanel optCard = new JPanel(new BorderLayout(10, 0));
                optCard.setAlignmentX(Component.LEFT_ALIGNMENT);
                optCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));
                optCard.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                styleOptionCard(optCard, selected);

                JRadioButton rb = new JRadioButton(
                        "<html><body style='width: 580px; padding: 3px 0;'><b>" + key + ".</b>  " + optText + "</body></html>");
                rb.setFont(StudentTheme.FONT_BASE.deriveFont(15f));
                rb.setForeground(StudentTheme.TEXT_DARK);
                rb.setOpaque(false);
                rb.setFocusPainted(false);
                rb.setSelected(selected);

                final String k = key;
                Runnable selectAction = () -> {
                    rb.setSelected(true);
                    userAnswers.set(index, k);
                    refreshOptionCards();
                    updateProgressAndPalette();
                };

                rb.addActionListener(e -> selectAction.run());
                optCard.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        selectAction.run();
                    }
                });

                optCard.putClientProperty("key", key);
                optionsGroup.add(rb);
                optCard.add(rb, BorderLayout.CENTER);
                optionsPanel.add(optCard);
                optionsPanel.add(Box.createVerticalStrut(10));
            }
        }

        updateProgressAndPalette();

        btnPrev.setEnabled(index > 0);
        btnNext.setEnabled(index < questions.size() - 1);

        optionsPanel.revalidate();
        optionsPanel.repaint();
    }

    private void refreshOptionCards() {
        String currentAns = userAnswers.get(currentIndex);
        for (Component comp : optionsPanel.getComponents()) {
            if (comp instanceof JPanel panel) {
                Object key = panel.getClientProperty("key");
                if (key != null) {
                    styleOptionCard(panel, key.equals(currentAns));
                }
            }
        }
        optionsPanel.repaint();
    }

    private void styleOptionCard(JPanel card, boolean selected) {
        if (selected) {
            card.setBackground(StudentTheme.BLUE_SOFT);
            card.setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(StudentTheme.PRIMARY_BLUE, 2, true),
                    new EmptyBorder(10, 14, 10, 14)));
        } else {
            card.setBackground(new Color(0xF8, 0xFA, 0xFC));
            card.setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(new Color(0xE2, 0xE8, 0xF0), 1, true),
                    new EmptyBorder(11, 15, 11, 15)));
        }
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void updateProgressAndPalette() {
        if (userAnswers == null) return;
        int answeredCount = 0;
        for (int i = 0; i < navigationGrid.getComponentCount(); i++) {
            JButton b = (JButton) navigationGrid.getComponent(i);
            boolean answered = i < userAnswers.size() && userAnswers.get(i) != null;
            if (answered) {
                answeredCount++;
                b.setForeground(Color.WHITE);
            } else if (i == currentIndex) {
                b.setForeground(StudentTheme.PRIMARY_BLUE);
            } else {
                b.setForeground(StudentTheme.TEXT_DARK);
            }
            b.repaint();
        }
        lblProgress.setText("Đã trả lời: " + answeredCount + " / " + userAnswers.size() + " câu");
    }

    private void startTimer() {
        timer = new javax.swing.Timer(1000, e -> {
            if (submitted) return;
            long elapsed = (System.currentTimeMillis() - startTime) / 1000;
            int remaining = timeLimitSeconds - (int) elapsed;

            if (remaining <= 0) {
                if (timer != null) timer.stop();
                lblTimer.setText("00:00");
                if (!submitted) {
                    submitQuiz();
                }
                JOptionPane.showMessageDialog(this,
                        "Đã hết thời gian làm bài! Hệ thống đã tự động thu bài.",
                        "Hết giờ", JOptionPane.WARNING_MESSAGE);
                return;
            }

            int min = remaining / 60;
            int sec = remaining % 60;
            lblTimer.setText(String.format("%02d:%02d", min, sec));

            if (remaining <= 60) {
                lblTimer.setForeground(new Color(0xF8, 0x71, 0x71));
                timerBadge.setBorder(new LineBorder(StudentTheme.RED, 2, true));
                lblWarningBanner.setBackground(new Color(0xFE, 0xE2, 0xE2));
                lblWarningBanner.setForeground(StudentTheme.RED);
                lblWarningBanner.setText("⏰ Khẩn cấp: Chỉ còn dưới 1 phút! Hệ thống sẽ tự động nộp bài khi hết giờ.");
                lblWarningBanner.setVisible(true);
            } else if (remaining <= 300) {
                lblTimer.setForeground(new Color(0xFB, 0xBF, 0x24));
                lblWarningBanner.setVisible(true);
            }
        });
        timer.start();
    }

    private void confirmSubmit() {
        if (submitted || userAnswers == null) return;

        int unanswered = 0;
        for (String ans : userAnswers) {
            if (ans == null) unanswered++;
        }

        String msg = "Bạn có chắc chắn muốn nộp bài thi?";
        if (unanswered > 0) {
            msg += "\n\nLưu ý: Bạn vẫn còn " + unanswered + " câu hỏi chưa chọn đáp án!";
        }

        int c = JOptionPane.showConfirmDialog(this, msg, "Xác nhận nộp",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (c == JOptionPane.YES_OPTION) {
            submitQuiz();
        }
    }

    private void submitQuiz() {
        if (submitted) return;
        submitted = true;
        btnSubmit.setEnabled(false);

        if (timer != null) {
            timer.stop();
            timer = null;
        }

        try {
            ObjectMapper mapper = new ObjectMapper();
            Map<String, Object> submission = new HashMap<>();
            submission.put("studentId", studentId);
            submission.put("quizId", quizId);
            submission.put("quizName", quizData.get("name"));
            submission.put("timeSpent", (System.currentTimeMillis() - startTime) / 1000);
            submission.put("questions", questions);
            submission.put("userAnswers", userAnswers);
            submission.put("images", quizData.get("images"));
            submission.put("submittedAt", System.currentTimeMillis());

            String json = mapper.writeValueAsString(submission);
            tcpClient.sendCommand("SUBMIT_QUIZ:" + json);
            lblStatus.setText("Đang gửi bài làm về máy chủ để chấm điểm...");
        } catch (Exception e) {
            submitted = false;
            btnSubmit.setEnabled(true);
            lblStatus.setForeground(StudentTheme.RED);
            lblStatus.setText("Lỗi nộp bài: " + e.getMessage());
        }
    }
}
