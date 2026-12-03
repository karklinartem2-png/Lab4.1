package repository;

import exception.DataAccessException;
import lombok.RequiredArgsConstructor;
import model.CorporateOrder;
import model.Loader;
import model.PersonalOrder;
import model.VanService;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@RequiredArgsConstructor
public class OrderRepository {
    private final String jdbcUrl;
    private final String user;
    private final String password;

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, user, password);
    }

    /**
     * Читает schema.sql из resources и создает таблицы при старте.
     */
    public void initDatabase() {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("schema.sql")) {
            if (is == null) {
                throw new DataAccessException("Файл schema.sql не найден в папке resources");
            }
            String sqlScript = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))
                    .lines()
                    .collect(Collectors.joining("\n"));

            try (Connection conn = getConnection();
                 Statement stmt = conn.createStatement()) {
                for (String query : sqlScript.split(";")) {
                    if (!query.isBlank()) {
                        stmt.execute(query.trim());
                    }
                }
            }
        } catch (Exception e) {
            throw new DataAccessException("Ошибка при инициализации базы данных", e);
        }
    }

    /**
     * Сохраняет подписку и все её опции в БД (с перезаписью при повторном email).
     */
    public void save(String email, VanService ord) {
        String mergeSubSql = """
                MERGE INTO orders (email, client_name, ord_type, van_type, base_price, active_orders, discount)
                KEY (email)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        String deleteOptionsSql = "DELETE FROM order_options WHERE order_email = ?";
        String insertOptionSql = "INSERT INTO order_options (order_email, loader_name, loader_price_per_hour, " +
                "loader_rental_hours) VALUES (?, ?, ?, ?)";

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false); // Начинаем транзакцию
            try (PreparedStatement subStmt = conn.prepareStatement(mergeSubSql);
                 PreparedStatement delOptStmt = conn.prepareStatement(deleteOptionsSql);
                 PreparedStatement insOptStmt = conn.prepareStatement(insertOptionSql)) {

                boolean isCorp = ord instanceof CorporateOrder;
                int licenses = isCorp ? ((CorporateOrder) ord).getActiveOrders() : 1;

                subStmt.setString(1, email);
                subStmt.setString(2, ord.getClientName());
                subStmt.setString(3, isCorp ? "CORPORATE" : "USER");
                subStmt.setString(4, ord.getVanType());
                subStmt.setDouble(5, ord.getBasePrice());
                subStmt.setInt(6, licenses);

                // Очищаем старые опции и записываем актуальный список
                delOptStmt.setString(1, email);
                delOptStmt.executeUpdate();

                for (Loader loader : ord.getHiredLoaders()) {
                    insOptStmt.setString(1, email);
                    insOptStmt.setString(2, loader.getLoadersName());
                    insOptStmt.setDouble(3, loader.getTotalPrice());
                    insOptStmt.addBatch();
                }
                insOptStmt.executeBatch();

                conn.commit(); // Фиксируем транзакцию
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при сохранении подписки для " + email, e);
        }
    }

    /**
     * Ищет подписку по email и подгружает её опции из второй таблицы.
     */
    public VanService findByEmail(String email) {
        String selectSubSql = "SELECT * FROM orders WHERE email = ?";

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(selectSubSql)) {

            stmt.setString(1, email);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapRowToOrder(conn, rs);
                }
                return null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при поиске подписки по email: " + email, e);
        }
    }

    /**
     * Возвращает все подписки из базы данных для аналитики Stream API.
     */
    public List<VanService> findAll() {
        String selectAllSql = "SELECT * FROM orders";
        List<VanService> result = new ArrayList<>();

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(selectAllSql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                result.add(mapRowToOrder(conn, rs));
            }
            return result;
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка при получении списка всех подписок", e);
        }
    }

    private VanService mapRowToOrder(Connection conn, ResultSet rs) throws SQLException {
        String email = rs.getString("email");
        String ownerName = rs.getString("owner_name");
        String subType = rs.getString("sub_type");
        String vanType = rs.getString("plan_name");
        double basePrice = rs.getDouble("base_price");
        int activeOrders = rs.getInt("licenses_count");
        String promoCode = rs.getString("promo_code");
        double discount = rs.getDouble("discount");

        VanService ord;
        if ("CORPORATE".equalsIgnoreCase(subType)) {
            ord = new CorporateOrder(ownerName, basePrice, vanType, discount, activeOrders);//String clientName, double basePrice, String vanType, double discountRate, int activeOrders
        } else {
            ord = new PersonalOrder(ownerName, basePrice, vanType);
        }

        /*if (promoCode != null) {
            ord.setAppliedPromo(new PromoCode(promoCode, promoDiscount));
        }*/

        // Подгружаем связанные опции из таблицы order_options
        String selectOptionsSql = "SELECT loader_name, loader_price_per_hour, loader_rental_hours" +
                " FROM order_options WHERE order_email = ?";
        try (PreparedStatement optStmt = conn.prepareStatement(selectOptionsSql)) {
            optStmt.setString(1, email);
            try (ResultSet optRs = optStmt.executeQuery()) {
                while (optRs.next()) {
                    ord.addLoader(new Loader(
                            optRs.getString("loader_name"),
                            optRs.getDouble("loader_price_per_hour"),
                            optRs.getDouble("loader_rental_hours")
                    ));
                }
            }
        }

        return ord;
    }
}