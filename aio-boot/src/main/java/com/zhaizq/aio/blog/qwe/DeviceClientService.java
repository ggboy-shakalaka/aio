package com.zhaizq.aio.blog.qwe;

public class DeviceClientService {
    private DeviceService deviceService;

    public DeviceInfo info1() {
        DeviceStatus status = this.status1();
        return null;
    }

    public DeviceInfo info2() {
        DeviceStatus status = this.status2();
        return null;
    }

    public DeviceInfo info3() {
        DeviceStatus status = this.status3();

        return null;
    }

    public DeviceStatus status1() {
        // TODO 获取硬件状态

        return new DeviceStatus();
    }

    public DeviceStatus status2() {
        // TODO 获取硬件状态

        return new DeviceStatus();
    }

    public DeviceStatus status3() {
        // TODO 获取硬件状态

        return new DeviceStatus();
    }
}
