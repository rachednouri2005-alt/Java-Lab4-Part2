package org.touragency.model;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.touragency.exception.InvalidSubscriptionException;
import org.touragency.exception.PromoCodeExpiredException;

import java.util.ArrayList;
import java.util.List;

@Getter
@ToString
public abstract class Subscription {
    @Setter private String email;
    @Setter private String phone;
    @Setter private String planName = "STANDARD";
    private final String ownerName;
    private final double basePrice;
    private final List<PromoCode> appliedPromos = new ArrayList<>();
    private final List<Option> options = new ArrayList<>();

    public Subscription(String ownerName, double basePrice) {
        if (ownerName == null || ownerName.isBlank()) {
            throw new InvalidSubscriptionException("Owner name cannot be empty!");
        }

        if (!Double.isFinite(basePrice) || basePrice <= 0) {
            throw new InvalidSubscriptionException("Base price must be greater than zero!");
        }

        this.ownerName = ownerName;
        this.basePrice = basePrice;
    }

    public List<PromoCode> getAppliedPromos() {
        return List.copyOf(appliedPromos);
    }

    public List<Option> getOptions() {
        return List.copyOf(options);
    }

    public void addPromo(PromoCode promo) {
        if (promo == null) {
            throw new IllegalArgumentException("Promo code cannot be null!");
        }

        appliedPromos.add(promo);
    }

    public void addOption(Option option) {
        if (option == null) {
            throw new IllegalArgumentException("Option cannot be null!");
        }

        if (option.getName() == null || option.getName().isBlank()) {
            throw new IllegalArgumentException("Option name cannot be empty!");
        }

        if (!Double.isFinite(option.getPrice()) || option.getPrice() < 0) {
            throw new IllegalArgumentException("Invalid option price!");
        }

        options.add(option);
    }

    public double calculateOptionsPrice() {
        return options.stream()
                .mapToDouble(Option::getPrice)
                .sum();
    }

    public abstract double calculateBillingPrice() throws PromoCodeExpiredException;
}