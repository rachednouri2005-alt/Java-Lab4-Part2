package org.touragency;

import net.datafaker.Faker;
import org.touragency.billing.Billing;
import org.touragency.model.CorporateSubscription;
import org.touragency.model.Option;
import org.touragency.model.PromoCode;
import org.touragency.model.Subscription;
import org.touragency.model.UserSubscription;
import org.touragency.repository.SubscriptionRepository;
import org.touragency.service.impl.EmailNotificationService;
import org.touragency.service.impl.SmsNotificationService;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

public class Main {

    public static void main(String[] args) throws Exception {
        System.out.println("=== TOUR AGENCY LAB 4 PART 1 ===");
        System.out.println("Variant 13");

        SubscriptionRepository repository =
                new SubscriptionRepository("jdbc:h2:./data/skyservice_db");
        repository.initDatabase();

        EmailNotificationService emailService = new EmailNotificationService();
        Billing billing = new Billing(emailService, repository);

        if (billing.getTotalCustomers() == 0) {
            System.out.println("Database is empty. Generating 50 customers.");
            generateCustomers(billing);
        } else {
            System.out.println("Using customers saved in the H2 database.");
        }

        printStatistics(billing);
        demonstrateNotifications(repository, emailService);
    }

    private static void generateCustomers(Billing billing) throws Exception {
        Faker faker = new Faker();
        Random random = new Random();
        Set<String> usedEmails = new HashSet<>();

        LocalDate expirationDate = LocalDate.now().plusYears(1);
        PromoCode summer = new PromoCode("SUMMER10", 10, expirationDate);
        PromoCode vip = new PromoCode("VIP20", 20, expirationDate);

        List<Option> availableOptions = List.of(
                new Option("Travel Insurance", 1500),
                new Option("Airport Transfer", 2000),
                new Option("Premium Support", 1000),
                new Option("Hotel Booking", 3000)
        );

        for (int i = 0; i < 50; i++) {
            String name = faker.name().fullName();
            String email;

            do {
                email = faker.internet().emailAddress();
            } while (email.length() > 254
                    || !email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
                    || !usedEmails.add(email));

            String phone = "+799900000" + String.format(Locale.ROOT, "%02d", i);
            double basePrice = 5000 + random.nextInt(25001);

            Subscription subscription = random.nextBoolean()
                    ? new UserSubscription(name, basePrice)
                    : new CorporateSubscription(name, basePrice);

            for (Option option : availableOptions) {
                if (random.nextBoolean()) {
                    subscription.addOption(option);
                }
            }

            if (random.nextBoolean()) {
                subscription.addPromo(summer);
            }

            if (random.nextBoolean()) {
                subscription.addPromo(vip);
            }

            billing.registerSubscription(email, phone, subscription);
            billing.deposit(email, basePrice + subscription.calculateOptionsPrice());
        }
    }

    private static void printStatistics(Billing billing) throws Exception {
        System.out.println("\n=== STREAM API ANALYTICS ===");
        System.out.println("Total customers: " + billing.getTotalCustomers());
        System.out.printf("Total revenue: %.2f RUB%n", billing.calculateTotalRevenue());
        System.out.println("Individual subscriptions: "
                + billing.countBySubscriptionType(UserSubscription.class));
        System.out.println("Corporate subscriptions: "
                + billing.countBySubscriptionType(CorporateSubscription.class));

        List<Subscription> vipClients = billing.findVipClients(20_000);

        System.out.println("\n=== VIP CLIENTS (OVER 20000 RUB) ===");
        for (Subscription subscription : vipClients) {
            System.out.printf(
                    "%s | %.2f RUB%n",
                    subscription.getOwnerName(),
                    subscription.calculateBillingPrice()
            );
        }

        System.out.println("Total VIP clients: " + vipClients.size());
    }

    private static void demonstrateNotifications(
            SubscriptionRepository repository,
            EmailNotificationService emailService
    ) {
        System.out.println("\n=== EMAIL AND SMS DEMO ===");

        SmsNotificationService smsService = new SmsNotificationService();
        String message = "Thank you for using Tour Agency!";

        for (SubscriptionRepository.CustomerContact contact
                : repository.findFirstThreeContacts()) {
            emailService.sendNotification(contact.email(), message);
            smsService.sendNotification(contact.phone(), message);
        }
    }
}