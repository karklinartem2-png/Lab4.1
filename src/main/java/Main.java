import exception.InvalidEmailException;
import exception.InvalidVanException;
import exception.VanServiceNotFoundException;
import model.*;
import net.datafaker.Faker;
import service.ConsoleNotificationService;
import service.NotificationService;
import logistics.*;
import service.impl.EmailNotification;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws InvalidEmailException {
        NotificationService emailService = new EmailNotification();
        VanLogistics vanLogistics = new VanLogistics(emailService);

        // 1. Генерация 50 пользователей через Datafaker (со случайными Option и PromoCode)
        generateTestUsers(vanLogistics, 50);

        // 2. Демонстрация аналитики через Stream API
        System.out.println("=== АНАЛИТИКА STREAM API ===");
        System.out.println("Всего записей в базе: " + vanLogistics.getDatabase().size());
        System.out.println("Общая прогнозируемая выручка: " + vanLogistics.calculateTotalRevenue() + " руб.");
        System.out.println("Количество заказов с размером грузовика BIG: " + vanLogistics.countByVan("BIG"));

        // Поиск VIP-клиентов (чек > 1000 руб.)
        List<VanService> vipClients = vanLogistics.findVipClients(1000.0);
        System.out.println("VIP-клиентов (чек > 1000 руб.): " + vipClients.size());
        vipClients.stream()
                .limit(5) // Выводим первых 5 для наглядности
                .forEach(serv -> System.out.printf("  * %s [%s] — %.2f руб. (опций: %d)%n",
                        serv.getClientName(), serv.getVanType(), serv.calculateOrderPrice(), serv.getHiredLoaders().size()));

        // Группировка по тарифам
        System.out.println("\nРаспределение по тарифам:");
        Map<String, List<VanService>> grouped = vanLogistics.groupByPlan();
        grouped.forEach((plan, subs) -> System.out.printf("  - Грузовик %s: %d чел.%n", plan, subs.size()));

        // 3. Демонстрация оплаты и обработки исключений (из ЛР №3 ч.1)
        System.out.println("\n=== ПРОВЕРКА ОБРАБОТКИ ИСКЛЮЧЕНИЙ ===");
        try {
            // Берем первый попавшийся реальный email из сгенерированной базы и проводим оплату
            String existingEmail = vanLogistics.getDatabase().keySet().iterator().next();
            vanLogistics.processPaymentByEmail(existingEmail);

            // Пытаемся оплатить несуществующий email (вызовет VanServiceNotFoundException)
            vanLogistics.processPaymentByEmail("scam_user@sky.ru");
        } catch (VanServiceNotFoundException e) {
            System.out.println("[Перехвачено проверяемое исключение]: " + e.getMessage());
        }

        try {
            // Пытаемся создать подписку с отрицательной ценой (вызовет InvalidVanServiceException)
            new PersonalOrder("Тест Ошибки", -500.0, "SMALL");
        } catch (InvalidVanException e) {
            System.out.println("[Перехвачено непроверяемое исключение]: " + e.getMessage());
        }
    }

    /**
     * Метод-генератор тестовых пользователей с помощью библиотеки Datafaker.
     */
    private static void generateTestUsers(VanLogistics vanLogistics, int count) {
        Faker faker = new Faker(new Locale("ru"));
        String[] plans = {"SMALL", "AVERAGE", "BIG"};
        String[] availableOptions = {"Арсен", "Кирилл", "Иван", "Дементий", "Константин"};

        for (int i = 0; i < count; i++) {
            // Добавляем индекс i в начало, чтобы гарантировать 100% уникальность ключей в HashMap
            String email = i + "_" + faker.internet().emailAddress();
            String name = faker.name().fullName();
            String plan = plans[faker.random().nextInt(plans.length)];
            double basePrice = faker.number().randomDouble(2, 200, 600);

            VanService serv;
            // Каждый 5-й клиент — корпоративный (демонстрация @SuperBuilder)
            if (i % 5 == 0) {
                serv = CorporateOrder.builder()
                        .clientName(faker.company().name())
                        .basePrice(basePrice)
                        .vanType(plan)
                        .build();
            } else {
                serv = PersonalOrder.builder()
                        .clientName(name)
                        .basePrice(basePrice)
                        .vanType(plan)
                        .build();

                // Добавляем от 1 до 3 случайных опций (Option)
                int optionsCount = faker.number().numberBetween(1, 4);
                for (int j = 0; j < optionsCount; j++) {
                    String optName = availableOptions[faker.random().nextInt(availableOptions.length)];
                    double optPrice = faker.number().numberBetween(50, 150);
                    serv.addLoader(Loader.builder()
                            .loadersName(optName)
                            .pricePerHour(optPrice)
                            .build());
                }
            }

            vanLogistics.registerVanService(email, serv);
        }
    }
}
