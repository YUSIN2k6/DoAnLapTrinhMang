package com.vku.lanmonitor.server;

import com.vku.lanmonitor.server.service.QuizService;
import com.vku.lanmonitor.server.socket.TcpBroadcastService;
import com.vku.lanmonitor.server.socket.TcpServerService;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

public class LanServerApplication {

    public static void main(String[] args) {
        System.setProperty("file.encoding", "UTF-8");
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(System.err, true, StandardCharsets.UTF_8));

        TcpBroadcastService broadcastService = new TcpBroadcastService();
        QuizService quizService = new QuizService();
        TcpServerService serverService = new TcpServerService(broadcastService, quizService);

        Runtime.getRuntime().addShutdownHook(new Thread(serverService::stopServer));
        serverService.startServer();
    }
}
