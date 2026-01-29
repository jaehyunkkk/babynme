package com.babynme.app.api.device.service;

import com.babynme.app.domain.device.repository.UserDeviceRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class DeviceService {
    private final UserDeviceRepository userDeviceRepository;

    public DeviceService(UserDeviceRepository userDeviceRepository) {
        this.userDeviceRepository = userDeviceRepository;
    }

    public void upsertFcmToken(UUID userId, UUID deviceId, String platform, String fcmToken) {
        if (fcmToken == null || fcmToken.isBlank()) {
            return;
        }
        if (deviceId == null) {
            throw new ResponseStatusException(BAD_REQUEST, "deviceId is required");
        }
        if (platform == null || platform.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "platform is required");
        }
        userDeviceRepository.upsertFcmToken(deviceId, userId, platform, fcmToken);
    }

    public void disableDevice(UUID userId, UUID deviceId) {
        int updated = userDeviceRepository.disableDevice(deviceId, userId);
        if (updated == 0) {
            throw new ResponseStatusException(NOT_FOUND, "Device not found");
        }
    }
}
