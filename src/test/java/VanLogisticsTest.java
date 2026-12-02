import exception.DuplicateClientException;
import exception.InvalidVanException;
import exception.VanServiceNotFoundException;
import logistics.VanLogistics;
import model.CorporateOrder;
import model.Loader;
import model.PersonalOrder;
import model.VanService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import service.NotificationService;
import service.impl.EmailNotification;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VanLogisticsTest {

    private VanLogistics vanLogistics;

    @BeforeEach
    void setUp() {
        vanLogistics = new VanLogistics(new EmailNotification());
    }

    @Test
    @DisplayName("1. Расчет цены: грузовик AVERAGE")
    void shouldCalculatePriceWithOptionsAndPromoCode() {
        PersonalOrder serv = PersonalOrder.builder()
                .clientName("Иван Иванов")
                .basePrice(500.0)
                .vanType("AVERAGE")
                .build();

        // Добавляем 2 опции: 100 + 200 = 300 руб. (Итого до скидки: 700 + 300 = 1000 руб.)
        serv.addLoader(Loader.builder().loadersName("Андрей").pricePerHour(100.0).build());
        serv.addLoader(Loader.builder().loadersName("Арсений").pricePerHour(200.0).build());

        // Act (Выполнение тестируемого действия)
        double actualPrice = serv.calculateOrderPrice();

        // Assert (Проверка результата с допустимой погрешностью 0.01 для double)
        assertEquals(800.0, actualPrice, 0.01, "Итоговая цена должна учитывать тариф, опции и скидку 20%");
    }

    @Test
    @DisplayName("2. Исключение: отрицательная цена при создании заказа")
    void shouldThrowExceptionWhenPriceIsNegative() {
        // Arrange
        double invalidPrice = -150.0;

        // Act & Assert (Для проверки исключений действие оборачивается внутрь assertThrows)
        assertThrows(InvalidVanException.class, () -> {
            new PersonalOrder("Захаров Павел", invalidPrice, "AVERAGE");
        }, "Создание заказа с отрицательной ценой должно вызывать InvalidVanException");
    }

    @Test
    @DisplayName("3. Stream API: фильтрация VIP-клиентов выше заданного порога")
    void shouldFindOnlyVipClientsAboveThreshold() {
        // Arrange
        // Клиент 1: BASIC 300 руб. (чек = 300.0) -> НЕ VIP
        VanService regularUser = new PersonalOrder("Обычный Клиент", 300.0, "AVERAGE");
        // Клиент 2: PREMIUM 800 руб. (800 * 1.90 = 1520.0) -> VIP
        VanService vipUser = new PersonalOrder("VIP Клиент", 1200.0, "BIG");
        // Клиент 3: Корпоративный
        VanService corpUser = new CorporateOrder("ООО Ромашка", 400.0, "AVERAGE", 5);

        vanLogistics.registerVanService("user1@test.ru", regularUser);
        vanLogistics.registerVanService("user2@test.ru", vipUser);
        vanLogistics.registerVanService("corp@test.ru", corpUser);

        // Act (Ищем клиентов с чеком строго больше 1000 руб.)
        List<VanService> vipClients = vanLogistics.findVipClients(1000.0);

        // Assert
        assertEquals(1, vipClients.size(), "В списке должно быть ровно 2 VIP-клиента");
        assertFalse(vipClients.contains(regularUser), "Обычный клиент с чеком 300 руб. не должен попасть в VIP");
        assertTrue(vipClients.contains(vipUser), "VIP-клиент должен быть в списке");
    }

    @Test
    @DisplayName("4. Stream API: подсчет общей прогнозируемой выручки")
    void shouldCalculateTotalRevenueCorrectly() {
        // Arrange
        // Подписка 1: BASIC 400 руб. -> 400.0
        VanService sub1 = new PersonalOrder("Клиент 1", 400.0, "BASIC");
        // Подписка 2: BASIC 500 руб. + опция 100 руб. -> 600.0
        VanService sub2 = new PersonalOrder("Клиент 2", 500.0, "BASIC");
        sub2.addLoader(new Loader("Арсений", 2, 500));

        vanLogistics.registerVanService("a@test.ru", sub1);
        vanLogistics.registerVanService("b@test.ru", sub2);

        // Act
        double totalRevenue = vanLogistics.calculateTotalRevenue();

        // Assert (Ожидаем 400.0 + 500.0 + 500*2 = 1900.0)
        assertEquals(1900.0, totalRevenue, 0.01, "Общая выручка должна быть равна сумме чеков всех заказов");
    }

    @Test
    @DisplayName("5. Исключение: дублирование пользователя")
    void shouldThrowExceptionWhenTryingToAddSameClient() {
        // Arrange
        PersonalOrder badOrd = new PersonalOrder("Aboba@mail.ru", 200, "SMALL");
        PersonalOrder badOrd2 = new PersonalOrder("Aboba@mail.ru", 200, "SMALL");
        NotificationService emailService = new EmailNotification();
        VanLogistics vanLogistics1 = new VanLogistics(emailService);
        vanLogistics1.registerVanService("Aboba@mail.ru", badOrd);

        // Act & Assert
        assertThrows(DuplicateClientException.class, () -> {
            vanLogistics1.registerVanService("Aboba@mail.ru", badOrd2);
        }, "Создание заказа уже зарегистрированным email должно вызывать исключение DuplicateClientException");
    }

    @Test
    @DisplayName("6. Исключение: попытка оплаты несуществующего Email")
    void shouldThrowExceptionWhenEmailNotFound() {
        String nonExistentEmail = "scam@sky.ru";

        assertThrows(VanServiceNotFoundException.class, () -> {
            vanLogistics.processPaymentByEmail(nonExistentEmail);
        }, "Оплата по отсутствующему в базе email должна выбрасывать VanServiceNotFoundException");
    }

}