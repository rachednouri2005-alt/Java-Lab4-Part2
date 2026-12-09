
package org.touragency.service.impl;

import org.touragency.service.NotificationService;

public class SmsNotificationService implements NotificationService {

    @Override
    public void sendNotification(String phoneNumber, String message) {

        if (phoneNumber == null ||
                !phoneNumber.matches("(\\+7|8)\\d{10}")) {
            System.out.println("Invalid phone number!");
            return;
        }

        System.out.println("----- SMS NOTIFICATION -----");
        System.out.println("To: " + phoneNumber);
        System.out.println("Message: " + message);
        System.out.println("----------------------------");
    }
}
