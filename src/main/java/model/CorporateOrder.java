package model;

import lombok.Builder;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

@SuperBuilder
public class CorporateOrder extends VanService{
    @Getter
    private final double discountRate;

    public CorporateOrder(String clientName, double basePrice, String vanType, double discountRate) {
        super(clientName, basePrice, vanType);
        this.discountRate = discountRate;
    }

    @Override
    public double calculateOrderPrice() {
        double totalPrice = getBasePrice();
        for (Loader loader : getHiredLoaders()) {
            totalPrice += loader.getTotalPrice();
        }
        return totalPrice * (1 - discountRate);
    }
}
