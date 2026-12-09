package org.touragency.billing;

import org.touragency.exception.DuplicateSubscriptionException;
import org.touragency.exception.InsufficientFundsException;
import org.touragency.exception.InvalidEmailException;
import org.touragency.exception.PromoCodeExpiredException;
import org.touragency.exception.SubscriptionNotFoundException;
import org.touragency.model.Subscription;
import org.touragency.repository.SubscriptionRepository;
import org.touragency.service.NotificationService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Billing {
    private final Map<String, Double> balances = new HashMap<>();

    private final NotificationService notificationService;
    private final SubscriptionRepository repository;

    public Billing(NotificationService notificationService,
                   SubscriptionRepository repository) {
        this.notificationService = notificationService;
        this.repository = repository;
    }

    public void registerSubscription(String email, String phone, Subscription sub)
            throws DuplicateSubscriptionException {
        if (email == null || email.length() > 254
                || !email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            throw new InvalidEmailException("Invalid email address!");
        }

        if (phone == null || !phone.matches("\\+[1-9][0-9]{7,14}")) {
            throw new IllegalArgumentException(
                    "Phone must start with + and contain 8 to 15 digits."
            );
        }

        if (sub == null) {
            throw new IllegalArgumentException("Subscription cannot be null!");
        }

        if (repository.findByEmail(email).isPresent()) {
            throw new DuplicateSubscriptionException(
                    "Customer with email " + email + " already exists!"
            );
        }

        repository.save(email, phone, sub);
        balances.put(email, 0.0);
        System.out.println("Customer registered: " + email);
    }

    public void deposit(String email, double amount)
            throws SubscriptionNotFoundException {
        if (repository.findByEmail(email).isEmpty()) {
            throw new SubscriptionNotFoundException("Customer not found: " + email);
        }

        if (!Double.isFinite(amount) || amount <= 0) {
            throw new IllegalArgumentException("Deposit amount must be positive!");
        }

        balances.merge(email, amount, Double::sum);
    }

    public double processPaymentByEmail(String email)
            throws SubscriptionNotFoundException,
            PromoCodeExpiredException,
            InsufficientFundsException {
        Subscription sub = repository.findByEmail(email).orElseThrow(
                () -> new SubscriptionNotFoundException(
                        "Customer with email " + email + " is not registered!"
                )
        );

        double price = sub.calculateBillingPrice();
        double balance = balances.getOrDefault(email, 0.0);

        if (balance < price) {
            throw new InsufficientFundsException(
                    "Insufficient funds! Required: " + price
                            + " RUB, available: " + balance + " RUB."
            );
        }

        balances.put(email, balance - price);

        System.out.printf(
                "Payment successful! Customer: %s, Amount: %.2f RUB%n",
                sub.getOwnerName(), price
        );

        notificationService.sendNotification(
                email, "Payment successful! Amount: " + price + " RUB."
        );
        return price;
    }

    public List<Subscription> getAllSubscriptions() {
        return repository.findAll();
    }

    public List<Subscription> findVipClients(double minPrice) {
        return repository.findAll().stream()
                .filter(sub -> getBillingPrice(sub) > minPrice)
                .toList();
    }

    public double calculateTotalRevenue() {
        return repository.findAll().stream()
                .mapToDouble(this::getBillingPrice)
                .sum();
    }

    public long countBySubscriptionType(Class<? extends Subscription> type) {
        return repository.findAll().stream()
                .filter(type::isInstance)
                .count();
    }

    public int getTotalCustomers() {
        return repository.findAll().size();
    }

    private double getBillingPrice(Subscription sub) {
        try {
            return sub.calculateBillingPrice();
        } catch (PromoCodeExpiredException e) {
            throw new IllegalStateException(
                    "Cannot calculate price for " + sub.getOwnerName(), e
            );
        }
    }
}