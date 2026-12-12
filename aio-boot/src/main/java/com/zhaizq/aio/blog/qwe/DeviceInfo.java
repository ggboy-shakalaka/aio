package com.zhaizq.aio.blog.qwe;

import lombok.Data;

@Data
public class DeviceInfo {
    private String id;
    private String name;
    private String serial;
    private String type;

    private String armStatus;
    private String alarmStatus;

    private String capture;
    private String hddInfo;

    private DeviceStatus status;
}
