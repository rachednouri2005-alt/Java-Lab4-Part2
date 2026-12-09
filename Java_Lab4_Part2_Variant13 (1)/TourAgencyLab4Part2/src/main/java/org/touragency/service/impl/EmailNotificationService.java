package org.touragency.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.touragency.service.NotificationService;

@Slf4j
public class EmailNotificationService implements NotificationService {

    @Override
    public void sendNotification(String email, String message) {

        log.info("----- EMAIL NOTIFICATION -----");
        log.info("To: {}", email);
        log.info("Message: {}", message);
        log.info("------------------------------");
    }
}