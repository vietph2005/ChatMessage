package com.chatmessage.domain.repository;

public interface PushNotificationPort {
    void sendSilentWakeupPush(String recipientId);
}
