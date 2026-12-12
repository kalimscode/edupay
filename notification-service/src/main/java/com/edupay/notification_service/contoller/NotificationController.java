
package com.edupay.notification_service.contoller;

import com.edupay.notification_service.client.UserClient;
import com.edupay.notification_service.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final UserClient userClient;

    public NotificationController(
            NotificationService notificationService,
            UserClient userClient
    ) {
        this.notificationService = notificationService;
        this.userClient = userClient;
    }

    @GetMapping("/me")
    public ResponseEntity<?> getMyNotifications(
            JwtAuthenticationToken authentication
    ) {

        String accessToken =
                authentication.getToken().getTokenValue();

        Long userId =
                userClient.getCurrentUserId(accessToken);

        return ResponseEntity.ok(
                notificationService.getMyNotifications(userId)
        );
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<?> markRead(
            @PathVariable Long id,
            JwtAuthenticationToken authentication
    ) {

        String accessToken =
                authentication.getToken().getTokenValue();

        Long userId =
                userClient.getCurrentUserId(accessToken);

        return ResponseEntity.ok(
                notificationService.markRead(userId, id)
        );
    }
}
