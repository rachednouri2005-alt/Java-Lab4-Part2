package org.touragency.model;

import lombok.Getter;
import lombok.ToString;
import org.touragency.exception.InvalidSubscriptionException;
import org.touragency.exception.PromoCodeExpiredException;

@Getter
@ToString(callSuper = true)
public class CorporateSubscription extends Subscription {

    private final double corporateDiscount;
    private final int licensesCount;

    public CorporateSubscription(String ownerName,
                                 double basePrice) {

        this(ownerName, basePrice, 1);
    }

    public CorporateSubscription(String ownerName, double basePrice, int licensesCount) {
        super(ownerName, basePrice);
        if (licensesCount < 1) {
            throw new InvalidSubscriptionException(
                    "Количество лицензий должно быть положительным."
            );
        }
        this.licensesCount = licensesCount;
        this.corporateDiscount = 10.0;
    }

    @Override
    public double calculateBillingPrice()
            throws PromoCodeExpiredException {

        double finalPrice =
                getBasePrice() + calculateOptionsPrice();

        // Apply corporate discount
        finalPrice = finalPrice * (1 - corporateDiscount / 100);

        // Apply promotional discounts
        for (PromoCode promo : getAppliedPromos()) {

            promo.checkExpiration();

            double discount = promo.getDiscount();

            finalPrice = finalPrice * (1 - discount / 100);
        }

        return finalPrice;
    }
}