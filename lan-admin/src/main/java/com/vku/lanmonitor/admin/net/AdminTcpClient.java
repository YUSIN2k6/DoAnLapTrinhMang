package com.vku.lanmonitor.admin.net;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

public class AdminTcpClient {
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private Consumer<String> messageListener;
    private Thread readerThread;
    private volatile boolean isConnected = false;
    private volatile boolean shouldStop = false;
    private String connectedHost = "localhost";
    private int connectedPort = 9999;

    public AdminTcpClient() {
    }

    public void connect(String host, int port) throws Exception {
        if (isConnected) {
            disconnect();
        }
        
        socket = new Socket(host, port);
        this.connectedHost = host;
        this.connectedPort = port;
        out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
        in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        isConnected = true;
        shouldStop = false;

        readerThread = new Thread(this::readMessages);
        readerThread.setDaemon(true);
        readerThread.start();

        notifyListener("CONNECTED");
    }

    public void disconnect() {
        shouldStop = true;
        isConnected = false;
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (Exception ignored) {
        }
        try {
            if (out != null) {
                out.close();
            }
        } catch (Exception ignored) {
        }
        try {
            if (in != null) {
                in.close();
            }
        } catch (Exception ignored) {
        }
        notifyListener("DISCONNECTED");
    }

    public void sendCommand(String cmd) {
        if (!isConnected || out == null) {
            notifyListener("ERROR:Không kết nối tới server");
            return;
        }
        out.println(cmd);
    }

    public void setMessageListener(Consumer<String> listener) {
        this.messageListener = listener;
    }

    public boolean isConnected() {
        return isConnected;
    }

    public String getConnectedHost() {
        return connectedHost;
    }

    public int getConnectedPort() {
        return connectedPort;
    }

    private void readMessages() {
        try {
            String line;
            while (!shouldStop && (line = in.readLine()) != null) {
                notifyListener(line);
            }
        } catch (Exception e) {
            if (!shouldStop) {
                notifyListener("ERROR:Mất kết nối server: " + e.getMessage());
            }
        } finally {
            isConnected = false;
        }
    }

    private void notifyListener(String message) {
        if (messageListener != null) {
            messageListener.accept(message);
        }
    }
}
