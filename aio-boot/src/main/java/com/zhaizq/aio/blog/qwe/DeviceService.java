package com.zhaizq.aio.blog.qwe;

public class DeviceService {
    private DeviceClientService deviceClientService;

    public DeviceInfo deviceInfo(DeviceType type) {
        // TODO cache 10min

        DeviceInfo info = type == DeviceType.type1 ? deviceClientService.info1()
                : type == DeviceType.type2 ? deviceClientService.info2()
                : type == DeviceType.type3 ? deviceClientService.info3() : null;

        this.updateDeviceStatus(info.getStatus());
        return info;
    }

    public DeviceStatus syncDeviceStatus(DeviceType type) {
        DeviceStatus status =  type == DeviceType.type1 ? deviceClientService.status1()
                : type == DeviceType.type2 ? deviceClientService.status2()
                : type == DeviceType.type3 ? deviceClientService.status3() : null;

        this.updateDeviceStatus(status);
        return status;
    }

    private void updateDeviceStatus(DeviceStatus status) {
        // TODO insert to db
    }
}
