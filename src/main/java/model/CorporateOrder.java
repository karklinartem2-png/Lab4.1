package model;

import lombok.Builder;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

@SuperBuilder
public class CorporateOrder extends VanService{
    @Getter
    private final double discountRate;
    @Getter
    private final int activeOrders;

    public CorporateOrder(String clientName, double basePrice, String vanType, double discountRate, int activeOrders) {
        super(clientName, basePrice, vanType);
        this.discountRate = discountRate;
        this.activeOrders = Math.max(1, activeOrders);
    }

    @Override
    public double calculateOrderPrice() {
        double totalPrice = getBasePrice();
        for (Loader loader : getHiredLoaders()) {
            totalPrice += loader.getTotalPrice();
        }
        return totalPrice * (1 - discountRate)*activeOrders;
    }
}
