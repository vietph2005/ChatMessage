package com.chatmessage.infrastructure.push;

import com.chatmessage.domain.repository.PushNotificationPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class SilentPushNotificationAdapter implements PushNotificationPort {

    @Override
    public void sendSilentWakeupPush(String recipientId) {
        // Zero-Knowledge silent push trigger (payload contains only action: RECONNECT, no message content)
        log.info("Dispatched silent wake-up push notification to recipient: {}", recipientId);
    }
}
