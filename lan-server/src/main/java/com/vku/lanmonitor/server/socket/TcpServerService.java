package com.vku.lanmonitor.server.socket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vku.lanmonitor.server.model.ClientSession;
import com.vku.lanmonitor.server.service.QuizService;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
// import org.jcodec.api.JCodecException;
// import org.jcodec.common.io.NIOUtils;
// import java.awt.image.BufferedImage;
// import javax.imageio.ImageIO;

public class TcpServerService {

    private static final java.io.PrintStream OUT = new java.io.PrintStream(System.out, true, StandardCharsets.UTF_8);

    private static final String ADMIN_USER = "admin";
    private static final String DEFAULT_PASSWORD = "123456";
    private static final String STORAGE_DIR = "storage";
    private static final String RULES_FILE = STORAGE_DIR + "/exam_rules.json";
    private static final String ADMINS_FILE = STORAGE_DIR + "/admins.json";
    private static final String STUDENTS_FILE = STORAGE_DIR + "/students.json";

    private final TcpBroadcastService broadcastService;
    private final QuizService quizService;
    private final ObjectMapper mapper = new ObjectMapper();

    private ServerSocket serverSocket;
    private boolean isRunning = false;
    private final ExecutorService threadPool = Executors.newCachedThreadPool();

    private final Map<String, ClientSession> activeClients = new ConcurrentHashMap<>();
    private final Map<String, Boolean> captureRequests = new ConcurrentHashMap<>();

    public TcpServerService(TcpBroadcastService broadcastService, QuizService quizService) {
        this.broadcastService = broadcastService;
        this.quizService = quizService;
    }

    public void requestCapture(String clientId) {
        captureRequests.put(clientId, true);
    }

    public void startServer() {
        try {
            serverSocket = new ServerSocket(9999);
            isRunning = true;
            OUT.println("Server connected (Port 9999)");

            Files.createDirectories(Paths.get("images"));
            Files.createDirectories(Paths.get(STORAGE_DIR));

            while (isRunning) {
                Socket clientSocket = serverSocket.accept();
                threadPool.execute(new ClientHandler(clientSocket));
            }
        } catch (Exception e) {
            System.err.println("Lỗi Server: " + e.getMessage());
        }
    }

    private class ClientHandler implements Runnable {
        private final Socket socket;
        private final String connectionId;
        private String role = "UNKNOWN";
        private String clientId;

        public ClientHandler(Socket socket) {
            this.socket = socket;
            this.connectionId = socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
            this.clientId = this.connectionId;
        }

        @Override
        public void run() {
            try (PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
                    BufferedReader in = new BufferedReader(
                            new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {

                String line;
                while ((line = in.readLine()) != null) {
                    handleLine(line, out);
                }
            } catch (Exception e) {
                // Kết nối đóng
            } finally {
                boolean wasRegistered = !"UNKNOWN".equals(role);
                boolean wasClient = "CLIENT".equals(role);

                if (wasRegistered) {
                    ClientSession removed = activeClients.remove(clientId);
                    captureRequests.remove(clientId);
                    broadcastService.unregister(connectionId);
                    broadcastService.unregister(clientId);

                    if (removed != null || wasClient) {
                        String timeStr = new java.text.SimpleDateFormat("HH:mm dd/MM/yyyy")
                                .format(new java.util.Date());
                        String name = (removed != null) ? removed.getPcName() : clientId;
                        String logLine = timeStr + " Máy: " + name + ", IP: " + connectionId + " đã rời đi";
                        broadcastService.broadcastToAdmins("SERVER_LOG:" + logLine);
                    }
                }

                if (wasClient) {
                    broadcastClientList();
                }
            }
        }

        private void handleLine(String line, PrintWriter out) {
            try {
                if (line.startsWith("STUDENT_LOGIN:")) {
                    handleStudentLogin(payload(line, "STUDENT_LOGIN:"), out);
                } else if (line.startsWith("ADMIN_LOGIN:")) {
                    handleAdminLogin(payload(line, "ADMIN_LOGIN:"), out);
                } else if (line.startsWith("ADMIN_REGISTER:")) {
                    handleAdminRegister(payload(line, "ADMIN_REGISTER:"), out);
                } else if (line.startsWith("CONNECT:")) {
                    handleConnect(payload(line, "CONNECT:"), out);
                } else if (line.startsWith("REQ_QUIZ_LIST")) {
                    out.println("RES_QUIZ_LIST:" + mapper.writeValueAsString(quizService.loadAllQuizzes()));
                } else if (line.startsWith("REQ_QUIZ_DETAIL:")) {
                    Object quiz = quizService.loadQuizById(payload(line, "REQ_QUIZ_DETAIL:"));
                    out.println("RES_QUIZ_DETAIL:" + (quiz == null ? "null" : mapper.writeValueAsString(quiz)));
                } else if (line.startsWith("SUBMIT_QUIZ:")) {
                    handleSubmitQuiz(payload(line, "SUBMIT_QUIZ:"), out);
                } else if (line.startsWith("REQ_CLIENT_LIST")) {
                    List<Map<String, String>> details = new ArrayList<>();
                    for (ClientSession session : activeClients.values()) {
                        Map<String, String> c = new HashMap<>();
                        c.put("id", session.getId());
                        c.put("ip", session.getIpAddress());
                        c.put("pcName", session.getPcName());
                        details.add(c);
                    }
                    out.println("RES_CLIENT_LIST:" + mapper.writeValueAsString(details));
                } else if (line.startsWith("REQ_QUIZ_ALL")) {
                    out.println("RES_QUIZ_ALL:" + mapper.writeValueAsString(quizService.loadAllQuizzes()));
                } else if (line.startsWith("SAVE_QUIZ:")) {
                    if (!"ADMIN".equals(role)) {
                        out.println("ERROR:admin_required");
                        return;
                    }
                    handleSaveQuiz(payload(line, "SAVE_QUIZ:"), out);
                } else if (line.startsWith("DELETE_QUIZ:")) {
                    if (!"ADMIN".equals(role)) {
                        out.println("ERROR:admin_required");
                        return;
                    }
                    handleDeleteQuiz(payload(line, "DELETE_QUIZ:"), out);
                } else if (line.startsWith("CAPTURE:")) {
                    handleCapture(payload(line, "CAPTURE:"), out);
                } else if (line.startsWith("SEND_ALERT:")) {
                    handleSendAlert(payload(line, "SEND_ALERT:"));
                } else if (line.startsWith("SAVE_FRAME:")) {
                    String resolved = resolveClientId(payload(line, "SAVE_FRAME:"));
                    if (resolved != null) {
                        requestCapture(resolved);
                        broadcastService.sendToClient(resolved, "CAPTURE_SCREEN");
                    } else {
                        out.println("CAPTURE_FAIL:not_found");
                    }
                } else if (line.startsWith("SHUTDOWN_SERVER")) {
                    if (!"ADMIN".equals(role)) {
                        out.println("ERROR:admin_required");
                        return;
                    }
                    out.println("SERVER_SHUTTING_DOWN");
                    new Thread(() -> {
                        try {
                            Thread.sleep(200);
                        } catch (InterruptedException ignored) {
                        }
                        stopServer();
                        System.exit(0);
                    }, "ServerShutdownThread").start();
                } else if (line.startsWith("REQ_WHITELIST")) {
                    out.println("RES_WHITELIST:" + String.join(",", loadWhitelist()));
                } else if (line.startsWith("UPDATE_WHITELIST_CONFIG:")) {
                    if (!"ADMIN".equals(role)) {
                        out.println("ERROR:admin_required");
                        return;
                    }
                    handleUpdateWhitelist(payload(line, "UPDATE_WHITELIST_CONFIG:"), out);
                } else if (line.startsWith("SCREEN:")) {
                    handleScreen(payload(line, "SCREEN:"));
                } else if (line.startsWith("SUSPICIOUS:")) {
                    handleSuspicious(payload(line, "SUSPICIOUS:"));
                } else if (line.startsWith("BROADCAST_MSG:")) {
                    if (!"ADMIN".equals(role)) {
                        out.println("ERROR:admin_required");
                        return;
                    }
                    handleBroadcastMsg(payload(line, "BROADCAST_MSG:"), out);
                } else if (line.startsWith("ACK_MSG:")) {
                    handleAckMsg(payload(line, "ACK_MSG:"));
                } else {
                    System.out.println("Lệnh không nhận diện từ [" + connectionId + "]: " + line);
                }
            } catch (Exception e) {
                System.err.println("Lỗi xử lý lệnh từ [" + connectionId + "]: " + e.getMessage());
                out.println("ERROR:" + e.getMessage());
            }
        }

        private void handleStudentLogin(String payload, PrintWriter out) {
            String[] parts = payload.split(":", 2);
            if (parts.length < 2 || parts[0].isBlank() || parts[1].isEmpty()) {
                out.println("LOGIN_FAIL");
                return;
            }
            String studentId = parts[0].trim();
            String password = parts[1];
            boolean matched = false;
            for (Map<String, String> acc : loadStudents()) {
                if (studentId.equalsIgnoreCase(acc.get("studentId")) && password.equals(acc.get("password"))) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                out.println("LOGIN_FAIL");
                return;
            }
            role = "STUDENT";
            clientId = studentId;
            broadcastService.registerStudent(connectionId, out);
            out.println("LOGIN_OK");
        }

        private void handleAdminLogin(String payload, PrintWriter out) {
            String[] parts = payload.split(":", 2);
            if (parts.length < 2 || parts[0].isBlank() || parts[1].isEmpty()) {
                out.println("ADMIN_FAIL");
                return;
            }
            String username = parts[0].trim();
            String password = parts[1];
            boolean matched = false;
            for (Map<String, String> acc : loadAdmins()) {
                if (username.equals(acc.get("username")) && password.equals(acc.get("password"))) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                out.println("ADMIN_FAIL");
                return;
            }
            role = "ADMIN";
            clientId = connectionId;
            broadcastService.registerAdmin(connectionId, out);
            out.println("ADMIN_OK");
        }

        private void handleAdminRegister(String payload, PrintWriter out) {
            String[] parts = payload.split(":", 2);
            if (parts.length < 2 || parts[0].isBlank() || parts[1].isBlank()) {
                out.println("ADMIN_REGISTER_FAIL:Vui lòng nhập đầy đủ tài khoản và mật khẩu!");
                return;
            }
            String username = parts[0].trim();
            String password = parts[1].trim();
            if (username.contains(" ") || username.contains(":")) {
                out.println("ADMIN_REGISTER_FAIL:Tên tài khoản không được chứa khoảng trắng hoặc dấu ':'!");
                return;
            }
            if (password.length() < 3) {
                out.println("ADMIN_REGISTER_FAIL:Mật khẩu phải có ít nhất 3 ký tự!");
                return;
            }
            synchronized (TcpServerService.this) {
                List<Map<String, String>> admins = loadAdmins();
                for (Map<String, String> acc : admins) {
                    if (username.equalsIgnoreCase(acc.get("username"))) {
                        out.println("ADMIN_REGISTER_FAIL:Tài khoản '" + username + "' đã tồn tại!");
                        return;
                    }
                }
                Map<String, String> newAcc = new HashMap<>();
                newAcc.put("username", username);
                newAcc.put("password", password);
                admins.add(newAcc);
                try {
                    saveAdmins(admins);
                    out.println("ADMIN_REGISTER_OK");
                } catch (Exception e) {
                    out.println("ADMIN_REGISTER_FAIL:Lỗi lưu tài khoản: " + e.getMessage());
                }
            }
        }

        private void handleConnect(String pcName, PrintWriter out) throws Exception {
            role = "CLIENT";
            String displayName = (pcName == null || pcName.isBlank()) ? "Chưa nhập tên" : pcName;
            ClientSession session = new ClientSession(connectionId, socket.getInetAddress().getHostAddress(),
                    displayName);
            clientId = connectionId;
            activeClients.put(clientId, session);
            broadcastService.registerClient(clientId, out);
            out.println("UPDATE_WHITELIST:" + String.join(",", loadWhitelist()));
            broadcastClientList();

            String timeStr = new java.text.SimpleDateFormat("HH:mm dd/MM/yyyy").format(new java.util.Date());
            String logLine = timeStr + " Máy: " + displayName + ", IP: " + connectionId + " đã tham gia";
            broadcastService.broadcastToAdmins("SERVER_LOG:" + logLine);
        }

        @SuppressWarnings("unchecked")
        private void handleSubmitQuiz(String json, PrintWriter out) {
            try {
                Map<String, Object> resultData = mapper.readValue(json, Map.class);
                quizService.saveQuizResult(resultData);
                out.println("SUBMIT_OK");
            } catch (Exception e) {
                System.err.println("Lỗi nộp bài: " + e.getMessage());
                out.println("SUBMIT_FAIL:" + e.getMessage());
            }
        }

        @SuppressWarnings("unchecked")
        private void handleSaveQuiz(String json, PrintWriter out) {
            try {
                String trimmed = json.trim();
                if (trimmed.startsWith("[")) {
                    quizService.saveAllQuizzes(mapper.readValue(trimmed, List.class));
                } else {
                    Object quiz = mapper.readValue(trimmed, Object.class);
                    List<Object> all = new ArrayList<>(quizService.loadAllQuizzes());
                    String quizId = quiz instanceof Map<?, ?> map ? String.valueOf(map.get("id")) : null;
                    boolean replaced = false;
                    if (quizId != null && !"null".equals(quizId)) {
                        for (int i = 0; i < all.size(); i++) {
                            Object item = all.get(i);
                            if (item instanceof Map<?, ?> map && quizId.equals(String.valueOf(map.get("id")))) {
                                all.set(i, quiz);
                                replaced = true;
                                break;
                            }
                        }
                    }
                    if (!replaced) {
                        all.add(quiz);
                    }
                    quizService.saveAllQuizzes(all);
                }
                out.println("SAVE_QUIZ_OK");
            } catch (Exception e) {
                System.err.println("Lỗi lưu đề thi: " + e.getMessage());
                out.println("SAVE_QUIZ_FAIL:" + e.getMessage());
            }
        }

        private void handleDeleteQuiz(String quizId, PrintWriter out) {
            try {
                List<Object> all = new ArrayList<>(quizService.loadAllQuizzes());
                boolean removed = all.removeIf(item -> item instanceof Map<?, ?> map
                        && quizId.equals(String.valueOf(map.get("id"))));
                if (removed) {
                    quizService.saveAllQuizzes(all);
                    out.println("DELETE_QUIZ_OK");
                } else {
                    out.println("DELETE_QUIZ_FAIL:not_found");
                }
            } catch (Exception e) {
                System.err.println("Lỗi xóa đề thi: " + e.getMessage());
                out.println("DELETE_QUIZ_FAIL:" + e.getMessage());
            }
        }

        private void handleCapture(String target, PrintWriter out) {
            String resolved = resolveClientId(target);
            if (resolved == null) {
                out.println("CAPTURE_FAIL:not_found");
                return;
            }
            broadcastService.sendToClient(resolved, "CAPTURE_SCREEN");
        }

        private void handleSendAlert(String payload) {
            String[] parts = payload.split(":", 2);
            if (parts.length == 0 || parts[0].isBlank()) {
                return;
            }
            String resolved = resolveClientId(parts[0]);
            if (resolved != null) {
                String message = parts.length > 1 ? parts[1] : "";
                broadcastService.sendToClient(resolved, "ALERT:" + message);
            }
        }

        private void handleUpdateWhitelist(String keywords, PrintWriter out) {
            try {
                List<String> newWhitelist = Arrays.asList(keywords.split(","));
                Files.createDirectories(Paths.get(STORAGE_DIR));
                mapper.writeValue(new File(RULES_FILE), newWhitelist);
                broadcastService.broadcastToClients("UPDATE_WHITELIST:" + String.join(",", newWhitelist));
                out.println("UPDATE_WHITELIST_OK");
            } catch (Exception e) {
                System.err.println("Lỗi cập nhật whitelist: " + e.getMessage());
                out.println("UPDATE_WHITELIST_FAIL:" + e.getMessage());
            }
        }

        private void handleScreen(String base64Image) {
            broadcastService.broadcastToAdmins("SCREEN_STREAM:" + connectionId + ":" + base64Image);
            if (clientId != null && captureRequests.getOrDefault(clientId, false)) {
                captureRequests.put(clientId, false);
                try {
                    String safeId = sanitizeFileName(clientId);
                    String fName = "cheat_" + safeId + "_" + System.currentTimeMillis() + ".jpg";
                    java.nio.file.Path filePath = safeResolve(Paths.get("images"), fName);
                    if (filePath != null) {
                        Files.write(filePath, Base64.getDecoder().decode(base64Image));
                        broadcastService.broadcastToAdmins("SAVE_FRAME_OK:" + fName);
                        String timeStr = new java.text.SimpleDateFormat("HH:mm dd/MM/yyyy").format(new java.util.Date());
                        ClientSession cs = activeClients.get(clientId);
                        String pc = cs != null ? cs.getPcName() : clientId;
                        broadcastService.broadcastToAdmins("SERVER_LOG:" + timeStr + " Đã lưu ảnh minh chứng máy " + pc + ": images/" + fName);
                    } else {
                        System.err.println("Rejected unsafe file path for client: " + clientId);
                    }
                } catch (Exception e) {
                    System.err.println("Lỗi lưu ảnh: " + e.getMessage());
                }
            }
        }

        private void handleSuspicious(String payload) {
            ClientSession session = activeClients.get(clientId);
            String pcName = session != null ? session.getPcName() : clientId;
            broadcastService.broadcastToAdmins("SUSPICIOUS:" + clientId + "|" + pcName + "|" + payload);

            String timeStr = new java.text.SimpleDateFormat("HH:mm dd/MM/yyyy").format(new java.util.Date());
            String logLine = timeStr + " Máy: " + pcName + ", IP: " + clientId + " Đang chuyển tab";
            broadcastService.broadcastToAdmins("SERVER_LOG:" + logLine);
        }

        private void handleBroadcastMsg(String payload, PrintWriter out) {
            String[] parts = payload.split(":");
            if (parts.length < 2) {
                out.println("ERROR:invalid_broadcast_format");
                return;
            }
            String encodedContent = parts[parts.length - 1];
            String target = String.join(":", java.util.Arrays.copyOf(parts, parts.length - 1));
            if ("ALL".equals(target)) {
                for (ClientSession cs : activeClients.values()) {
                    broadcastService.sendToClient(cs.getId(), "RECV_MSG:" + encodedContent);
                }
            } else {
                ClientSession cs = activeClients.get(target);
                if (cs != null) {
                    broadcastService.sendToClient(cs.getId(), "RECV_MSG:" + encodedContent);
                } else {
                    out.println("ERROR:client_not_found:" + target);
                }
            }
        }

        private void handleAckMsg(String clientId) {
        }
    }

    private void broadcastClientList() {
        try {
            broadcastService.broadcastToAdmins("BROADCAST_CLIENTS:" + mapper.writeValueAsString(clientNames()));
        } catch (Exception e) {
            System.err.println("Lỗi broadcast danh sách client: " + e.getMessage());
        }
    }

    private List<String> clientNames() {
        List<String> names = new ArrayList<>();
        for (ClientSession session : activeClients.values()) {
            names.add(session.getPcName());
        }
        return names;
    }

    private String resolveClientId(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String trimmed = token.trim();
        if (activeClients.containsKey(trimmed)) {
            return trimmed;
        }
        for (ClientSession session : activeClients.values()) {
            if (trimmed.equals(session.getPcName())) {
                return session.getId();
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private synchronized List<Map<String, String>> loadStudents() {
        List<Map<String, String>> students = new ArrayList<>();
        try {
            File file = new File(STUDENTS_FILE);
            if (file.exists()) {
                List<Map<String, Object>> raw = mapper.readValue(file, List.class);
                for (Map<String, Object> item : raw) {
                    Map<String, String> acc = new HashMap<>();
                    acc.put("studentId", String.valueOf(item.get("studentId")));
                    acc.put("fullName", String.valueOf(item.get("fullName")));
                    acc.put("password", String.valueOf(item.get("password")));
                    students.add(acc);
                }
                if (!students.isEmpty()) {
                    return students;
                }
            }
        } catch (Exception e) {
            System.err.println("Lỗi đọc students.json: " + e.getMessage());
        }
        return students;
    }

    @SuppressWarnings("unchecked")
    private synchronized List<Map<String, String>> loadAdmins() {
        List<Map<String, String>> admins = new ArrayList<>();
        try {
            File file = new File(ADMINS_FILE);
            if (file.exists()) {
                List<Map<String, Object>> raw = mapper.readValue(file, List.class);
                for (Map<String, Object> item : raw) {
                    Map<String, String> acc = new HashMap<>();
                    acc.put("username", String.valueOf(item.get("username")));
                    acc.put("password", String.valueOf(item.get("password")));
                    admins.add(acc);
                }
                if (!admins.isEmpty()) {
                    return admins;
                }
            }
        } catch (Exception e) {
            System.err.println("Lỗi đọc admins.json: " + e.getMessage());
        }
        Map<String, String> def = new HashMap<>();
        def.put("username", ADMIN_USER);
        def.put("password", DEFAULT_PASSWORD);
        admins.add(def);
        try {
            saveAdmins(admins);
        } catch (Exception ignored) {
        }
        return admins;
    }

    private synchronized void saveAdmins(List<Map<String, String>> admins) throws Exception {
        Files.createDirectories(Paths.get(STORAGE_DIR));
        mapper.writerWithDefaultPrettyPrinter().writeValue(new File(ADMINS_FILE), admins);
    }

    private List<String> loadWhitelist() {
        try {
            File file = new File(RULES_FILE);
            if (file.exists()) {
                return Arrays.asList(mapper.readValue(file, String[].class));
            }
        } catch (Exception e) {
            System.err.println("Lỗi đọc whitelist: " + e.getMessage());
        }
        return Arrays.asList(
                "Bài Thi Trắc Nghiệm", "Word", "Calculator", "Excel",
                "LAN Monitor", "Phòng chờ - LAN Monitor", "Đăng nhập - LAN Monitor",
                "Làm bài thi - LAN Monitor", "Kết quả bài thi - LAN Monitor",
                "Xác nhận", "Thông báo");
    }

    private static String payload(String line, String prefix) {
        return line.length() > prefix.length() ? line.substring(prefix.length()) : "";
    }

    /**
     * Sanitize filename to prevent path traversal attacks.
     * Removes path separators, ".." sequences, and other dangerous characters.
     */
    private static String sanitizeFileName(String input) {
        if (input == null) {
            return "unknown";
        }
        // Remove path traversal sequences and separators
        String sanitized = input
                .replaceAll("\\.\\.", "") // Remove ".." sequences
                .replaceAll("[\\\\/:*?\"<>|]", "_"); // Replace dangerous characters
        // Remove any remaining path separators
        sanitized = sanitized.replaceAll("[/\\\\]", "_");
        // Ensure we don't have empty or overly long filenames
        if (sanitized.isEmpty() || sanitized.length() > 100) {
            sanitized = "unknown";
        }
        return sanitized;
    }

    /**
     * Safely resolve a path within a base directory, preventing path traversal.
     */
    private static java.nio.file.Path safeResolve(java.nio.file.Path baseDir, String... paths) {
        try {
            java.nio.file.Path resolved = baseDir;
            for (String path : paths) {
                if (path == null)
                    continue;
                // Sanitize each component
                String sanitized = sanitizeFileName(path);
                resolved = resolved.resolve(sanitized);
            }
            // Ensure the resolved path is within the base directory
            java.nio.file.Path normalizedBase = baseDir.toAbsolutePath().normalize();
            java.nio.file.Path normalizedResolved = resolved.toAbsolutePath().normalize();
            if (!normalizedResolved.startsWith(normalizedBase)) {
                System.err.println("Path traversal attempt detected: " + baseDir + " -> " + resolved);
                return null;
            }
            return resolved;
        } catch (Exception e) {
            System.err.println("Error resolving path: " + e.getMessage());
            return null;
        }
    }

    public void stopServer() {
        isRunning = false;
        try {
            if (serverSocket != null) {
                serverSocket.close();
            }
            threadPool.shutdown();
        } catch (Exception ignored) {
        }
    }
}
