package logistics;

import exception.DuplicateClientException;
import exception.InvalidEmailException;
import exception.InvalidVanException;
import exception.VanServiceNotFoundException;
import lombok.Getter;
import model.VanService;
import service.NotificationService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class VanLogistics {
    @Getter
    private final Map<String, VanService> database = new HashMap<>();
    private final NotificationService notificationService;

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[А-Яа-яA-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    public VanLogistics(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    public void registerVanService(String email, VanService serv) throws InvalidEmailException, DuplicateClientException{
        validateEmail(email);
        if(database.containsKey(email)){
            throw new DuplicateClientException("попытка добавить существующий адрес");
        }

        database.put(email, serv);
    }

    public void processPaymentByEmail(String email) throws VanServiceNotFoundException {
        VanService serv = database.get(email);

        if (serv == null) {
            throw new VanServiceNotFoundException("Клиент с email " + email + " не зарегистрирован!");
        }

        double finalPrice = serv.calculateOrderPrice();
        String message = String.format("Уважаемый %s, списание за заказ прошло успешно. Итоговая сумма: %.2f руб.",
                serv.getClientName(), finalPrice);

        notificationService.sendNotification(message, email);
    }

    public List<VanService> findVipClients(double minAmount) {
        return database.values().stream()
                .filter(serv -> serv.calculateOrderPrice() > minAmount)
                .toList();
    }

    public double calculateTotalRevenue() {
        double total = database.values().stream()
                .mapToDouble(VanService::calculateOrderPrice)
                .sum();
        return Math.round(total * 100.0) / 100.0;
    }

    public long countByVan(String vanType) {
        return database.values().stream()
                .filter(serv -> serv.getVanType().equalsIgnoreCase(vanType))
                .count();
    }

    public Map<String, List<VanService>> groupByPlan() {
        return database.values().stream()
                .collect(Collectors.groupingBy(VanService::getVanType));
    }

    private void validateEmail(String email) throws InvalidEmailException {
        if (email == null || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new InvalidEmailException("Некорректный формат email: " + email);
        }
    }
}