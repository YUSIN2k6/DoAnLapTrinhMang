package com.vku.lanmonitor.server.model;

public class ClientSession {
    private String id; // ID kết nối (VD: 192.168.1.5:54321)
    private String ipAddress; // IP của sinh viên
    private String pcName; // Mã Sinh Viên (VD: 24ITB217)

    public ClientSession(String id, String ipAddress, String pcName) {
        this.id = id;
        this.ipAddress = ipAddress;
        this.pcName = pcName;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    public String getPcName() {
        return pcName;
    }

    public void setPcName(String pcName) {
        this.pcName = pcName;
    }
}
