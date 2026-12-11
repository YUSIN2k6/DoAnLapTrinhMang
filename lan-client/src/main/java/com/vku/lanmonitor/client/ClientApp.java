package com.vku.lanmonitor.client;

import com.vku.lanmonitor.client.service.SocketClientService;
import java.net.InetAddress;

public class ClientApp {

    public static void main(String[] args) {
        // 1. Tự động lấy tên Máy tính để làm định danh
        String pcName = "Unknown_PC";
        try {
            pcName = InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            pcName = System.getProperty("user.name", "Client_PC");
        }

        // 2. Lấy IP và Mã SV (nếu có) từ tham số truyền vào
        String serverIp = (args.length > 0 && !args[0].isBlank()) ? args[0] : "localhost";
        String displayId = (args.length > 1 && !args[1].isBlank())
                ? args[1].trim() + " (" + pcName + ")"
                : pcName;
        int serverPort = 9999;

        // 3. Khởi động luồng giám sát
        SocketClientService clientService = new SocketClientService(serverIp, serverPort, displayId);
        clientService.start();
    }
}