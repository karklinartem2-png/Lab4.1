package model;

import lombok.Builder;
import lombok.experimental.SuperBuilder;

@SuperBuilder
public class PersonalOrder extends VanService {

    public PersonalOrder(String clientName, double basePrice, String vanType){
        super(clientName, basePrice, vanType);
    }

    @Override
    public double calculateOrderPrice() {
        double totalPrice = getBasePrice();
        for (Loader loader: getHiredLoaders()) {
            totalPrice += loader.getTotalPrice();
        }
        return totalPrice;
    }
}
