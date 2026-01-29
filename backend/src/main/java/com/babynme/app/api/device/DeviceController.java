package com.babynme.app.api.device;

import com.babynme.app.api.device.dto.FcmTokenUpdateRequest;
import com.babynme.app.api.device.service.DeviceService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/devices")
public class DeviceController {
    private final DeviceService deviceService;

    public DeviceController(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @PutMapping("/me/fcm-token")
    public ResponseEntity<Void> upsertFcmToken(@AuthenticationPrincipal(expression = "userId") UUID userId,
                                               @RequestHeader("X-Device-ID") UUID deviceId,
                                               @RequestHeader("X-OS-Type") String platform,
                                               @RequestBody FcmTokenUpdateRequest request) {
        deviceService.upsertFcmToken(userId, deviceId, platform, request.fcmToken());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/me/{deviceId}/disable")
    public ResponseEntity<Void> disableDevice(@AuthenticationPrincipal(expression = "userId") UUID userId,
                                              @PathVariable UUID deviceId) {
        deviceService.disableDevice(userId, deviceId);
        return ResponseEntity.noContent().build();
    }
}
