package org.touragency.billing;

import org.junit.jupiter.api.Test;
import org.touragency.exception.InvalidSubscriptionException;
import org.touragency.exception.PromoCodeExpiredException;
import org.touragency.exception.SubscriptionNotFoundException;
import org.touragency.model.CorporateSubscription;
import org.touragency.model.Option;
import org.touragency.model.PromoCode;
import org.touragency.model.Subscription;
import org.touragency.model.UserSubscription;
import org.touragency.repository.SubscriptionRepository;
import org.touragency.service.impl.EmailNotificationService;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class BillingTest {

    @Test
    void testUserSubscriptionPrice() throws Exception {
        UserSubscription sub = new UserSubscription("Alice", 10_000);
        sub.addPromo(new PromoCode("SUMMER10", 10, LocalDate.now().plusDays(30)));
        sub.addPromo(new PromoCode("VIP20", 20, LocalDate.now().plusDays(30)));

        assertEquals(7_200.0, sub.calculateBillingPrice(), 0.01);
    }

    @Test
    void testCorporateSubscriptionPrice() throws Exception {
        CorporateSubscription sub = new CorporateSubscription("Company", 20_000);
        sub.addPromo(new PromoCode("VIP20", 20, LocalDate.now().plusDays(30)));

        assertEquals(14_400.0, sub.calculateBillingPrice(), 0.01);
    }

    @Test
    void testInvalidSubscriptionPrice() {
        assertThrows(InvalidSubscriptionException.class,
                () -> new UserSubscription("Alice", -500));
    }

    @Test
    void testSubscriptionNotFound() {
        Billing billing = newTestBilling();

        assertThrows(SubscriptionNotFoundException.class,
                () -> billing.processPaymentByEmail("unknown@example.com"));
    }

    @Test
    void testFindVipClients() throws Exception {
        Billing billing = newTestBilling();
        billing.registerSubscription("alice@example.com", "+79990000001",
                new UserSubscription("Alice", 10_000));
        billing.registerSubscription("bob@example.com", "+79990000002",
                new UserSubscription("Bob", 25_000));
        billing.registerSubscription("charlie@example.com", "+79990000003",
                new UserSubscription("Charlie", 30_000));
        billing.registerSubscription("david@example.com", "+79990000004",
                new UserSubscription("David", 20_000));

        List<Subscription> result = billing.findVipClients(20_000);

        assertEquals(2, result.size());
        assertTrue(result.stream().anyMatch(sub -> sub.getOwnerName().equals("Bob")));
        assertTrue(result.stream().anyMatch(sub -> sub.getOwnerName().equals("Charlie")));
    }

    @Test
    void testCalculateTotalRevenue() throws Exception {
        Billing billing = newTestBilling();
        billing.registerSubscription("alice@example.com", "+79990000001",
                new UserSubscription("Alice", 10_000));
        billing.registerSubscription("bob@example.com", "+79990000002",
                new UserSubscription("Bob", 15_000));
        billing.registerSubscription("company@example.com", "+79990000003",
                new CorporateSubscription("Company", 20_000));

        assertEquals(43_000.0, billing.calculateTotalRevenue(), 0.01);
    }

    @Test
    void testCountBySubscriptionType() throws Exception {
        Billing billing = newTestBilling();
        billing.registerSubscription("alice@example.com", "+79990000001",
                new UserSubscription("Alice", 10_000));
        billing.registerSubscription("bob@example.com", "+79990000002",
                new UserSubscription("Bob", 15_000));
        billing.registerSubscription("company@example.com", "+79990000003",
                new CorporateSubscription("Company", 20_000));

        assertEquals(2L, billing.countBySubscriptionType(UserSubscription.class));
        assertEquals(1L, billing.countBySubscriptionType(CorporateSubscription.class));
    }

    @Test
    void testExpiredPromoCode() {
        UserSubscription sub = new UserSubscription("Alice", 10_000);
        sub.addPromo(new PromoCode("OLD10", 10, LocalDate.now().minusDays(1)));

        assertThrows(PromoCodeExpiredException.class, sub::calculateBillingPrice);
    }

    @Test
    void testUserSubscriptionWithOptions() throws Exception {
        UserSubscription sub = new UserSubscription("Alice", 10_000);
        sub.addOption(new Option("Travel Insurance", 1_500));
        sub.addOption(new Option("Airport Transfer", 2_000));
        sub.addPromo(new PromoCode("SUMMER10", 10, LocalDate.now().plusDays(30)));

        assertEquals(12_150.0, sub.calculateBillingPrice(), 0.01);
    }

    @Test
    void testCorporateSubscriptionWithOptions() throws Exception {
        CorporateSubscription sub = new CorporateSubscription("Company", 20_000);
        sub.addOption(new Option("Travel Insurance", 1_500));
        sub.addOption(new Option("Airport Transfer", 2_000));
        sub.addPromo(new PromoCode("VIP20", 20, LocalDate.now().plusDays(30)));

        assertEquals(16_920.0, sub.calculateBillingPrice(), 0.01);
    }

    @Test
    void testSaveAndReloadSubscriptionWithOptionsAndPromo() throws Exception {
        SubscriptionRepository repository = newTestRepository();
        String email = "alice@example.com";
        LocalDate expirationDate = LocalDate.now().plusDays(30);

        UserSubscription original = new UserSubscription("Alice", 10_000);
        original.addOption(new Option("Travel Insurance", 1_500));
        original.addOption(new Option("Airport Transfer", 2_000));
        original.addPromo(new PromoCode("SUMMER10", 10, expirationDate));

        repository.save(email, "+79990000001", original);
        Subscription loaded = repository.findByEmail(email).orElseThrow();

        assertInstanceOf(UserSubscription.class, loaded);
        assertEquals("Alice", loaded.getOwnerName());
        assertEquals(2, loaded.getOptions().size());
        assertEquals(1, loaded.getAppliedPromos().size());
        assertEquals("SUMMER10", loaded.getAppliedPromos().get(0).getCode());
        assertEquals(expirationDate, loaded.getAppliedPromos().get(0).getExpirationDate());
        assertEquals(original.calculateBillingPrice(), loaded.calculateBillingPrice(), 0.01);
    }

    @Test
    void testDesktopRegistrationAndPayment() throws Exception {
        Billing billing = newTestBilling();
        String email = "office@example.com";
        String phone = "+79990000001";
        CorporateSubscription original = new CorporateSubscription("Office", 10_000, 5);
        original.setPlanName("PREMIUM");
        original.addOption(new Option("Airport Transfer", 2_000));

        billing.registerSubscription(email, phone, original);

        CorporateSubscription loaded = assertInstanceOf(
                CorporateSubscription.class, billing.getAllSubscriptions().get(0)
        );
        assertEquals(email, loaded.getEmail());
        assertEquals(phone, loaded.getPhone());
        assertEquals("PREMIUM", loaded.getPlanName());
        assertEquals(5, loaded.getLicensesCount());
        assertEquals(10_800.0, billing.calculateTotalRevenue(), 0.01);

        billing.deposit(email, 10_800);
        assertEquals(10_800.0, billing.processPaymentByEmail(email), 0.01);
        assertThrows(org.touragency.exception.InsufficientFundsException.class,
                () -> billing.processPaymentByEmail(email));
    }

    private Billing newTestBilling() {
        return new Billing(new EmailNotificationService(), newTestRepository());
    }

    private SubscriptionRepository newTestRepository() {
        String jdbcUrl = "jdbc:h2:mem:testdb_" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
        SubscriptionRepository repository = new SubscriptionRepository(jdbcUrl);
        repository.initDatabase();
        return repository;
    }
}