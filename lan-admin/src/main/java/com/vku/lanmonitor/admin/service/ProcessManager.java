package com.vku.lanmonitor.admin.service;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class ProcessManager {
    private static final String BASE_DIR = findBaseDir();

    private static String findBaseDir() {
        File current = new File(".").getAbsoluteFile();
        // Check current directory
        if (new File(current, "lan-server").isDirectory()) {
            return current.getAbsolutePath();
        }
        // Check parent directory
        if (current.getParentFile() != null && new File(current.getParentFile(), "lan-server").isDirectory()) {
            return current.getParentFile().getAbsolutePath();
        }
        // Fallback default
        return current.getAbsolutePath();
    }

    public interface LogListener {
        void onLog(String line);
    }

    private Process serverProcess;
    private final List<Process> childProcesses = new ArrayList<>();
    private LogListener logListener;

    public void setLogListener(LogListener listener) {
        this.logListener = listener;
    }

    public void log(String line) {
        if (logListener != null) {
            logListener.onLog(line);
        }
    }

    public boolean isServerRunning() {
        return serverProcess != null && serverProcess.isAlive();
    }

    public boolean isPortInUse(int port) {
        try (java.net.ServerSocket ss = new java.net.ServerSocket(port)) {
            return false;
        } catch (java.io.IOException e) {
            return true;
        }
    }

    private static String getJavaExecutable() {
        // Ưu tiên tìm javaw.exe của JDK 21+ (vì lan-server yêu cầu Java 21) và không bật cửa sổ console
        String[] searchRoots = {
                "C:\\Program Files\\Java",
                "C:\\Program Files\\Eclipse Adoptium",
                "C:\\Program Files\\Microsoft",
                "C:\\Program Files\\BellSoft",
                "C:\\Program Files\\Amazon Corretto",
                "C:\\Program Files\\Zulu"
        };
        for (String rootPath : searchRoots) {
            File root = new File(rootPath);
            if (root.isDirectory()) {
                File[] dirs = root.listFiles();
                if (dirs != null) {
                    for (File dir : dirs) {
                        String name = dir.getName().toLowerCase();
                        if (name.contains("21") || name.contains("22") || name.contains("23")
                                || name.contains("24") || name.contains("25")) {
                            File javaw = new File(dir, "bin\\javaw.exe");
                            if (javaw.exists()) {
                                return javaw.getAbsolutePath();
                            }
                        }
                    }
                }
            }
        }
        String javaHome = System.getenv("JAVA_HOME");
        if (javaHome != null && !javaHome.isEmpty()) {
            File javaw = new File(javaHome, "bin\\javaw.exe");
            if (javaw.exists()) {
                return javaw.getAbsolutePath();
            }
        }
        return "javaw";
    }

    public Process startServer() throws IOException {
        if (isServerRunning()) {
            log("[LAUNCHER] Server đã chạy rồi");
            return serverProcess;
        }

        File serverDir = new File(BASE_DIR, "lan-server");
        File serverJar = new File(serverDir, "target\\lan-server-0.0.3-SNAPSHOT.jar");
        if (!serverJar.exists()) {
            serverJar = new File(serverDir, "target\\lan-server-0.0.2-SNAPSHOT.jar");
        }
        if (!serverJar.exists()) {
            serverJar = new File(serverDir, "target\\lan-server-0.0.1-SNAPSHOT.jar");
        }

        if (!serverJar.exists()) {
            throw new IOException("Không tìm thấy Server JAR: " + serverJar.getAbsolutePath()
                    + "\nVui lòng build trước: cd lan-server && mvn clean package");
        }

        ProcessBuilder pb = new ProcessBuilder(
                getJavaExecutable(), "-Dfile.encoding=UTF-8", "-jar", serverJar.getAbsolutePath());
        pb.directory(new File(BASE_DIR));
        pb.redirectErrorStream(true);
        serverProcess = pb.start();

        final Process proc = serverProcess;
        Thread logReader = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log("[SERVER] " + line);
                }
                log("[LAUNCHER] Server đã tắt");
            } catch (Exception e) {
                if (proc.isAlive()) {
                    log("[LAUNCHER] Lỗi đọc log: " + e.getMessage());
                }
            }
        }, "ServerLogReader");
        logReader.setDaemon(true);
        logReader.start();

        return serverProcess;
    }

    public void stopServer() {
        if (serverProcess != null && serverProcess.isAlive()) {
            serverProcess.destroy();
            try {
                if (!serverProcess.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)) {
                    serverProcess.destroyForcibly();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    public Process launchApp(String moduleName, String jarName) throws IOException {
        File dir = new File(BASE_DIR, moduleName);
        File jar = new File(dir, "target\\" + jarName);

        if (!jar.exists()) {
            throw new IOException("Không tìm thấy JAR: " + jar.getAbsolutePath());
        }

        ProcessBuilder pb = new ProcessBuilder(
                "javaw", "-Dfile.encoding=UTF-8", "-jar", jar.getAbsolutePath());
        pb.directory(new File(BASE_DIR));
        Process p = pb.start();
        childProcesses.add(p);
        return p;
    }

    public void stopAll() {
        stopServer();
        for (Process p : childProcesses) {
            if (p.isAlive()) {
                p.destroy();
            }
        }
    }

    public static String getBaseDir() {
        return BASE_DIR;
    }
}
