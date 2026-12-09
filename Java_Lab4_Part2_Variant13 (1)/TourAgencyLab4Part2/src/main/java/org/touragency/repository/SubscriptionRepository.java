package org.touragency.repository;

import org.touragency.exception.DataAccessException;
import org.touragency.model.CorporateSubscription;
import org.touragency.model.Option;
import org.touragency.model.PromoCode;
import org.touragency.model.Subscription;
import org.touragency.model.UserSubscription;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Array;
import java.sql.Connection;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SubscriptionRepository {
    private final String jdbcUrl;

    public SubscriptionRepository(String jdbcUrl) {
        this.jdbcUrl = jdbcUrl;
    }

    public void initDatabase() {
        try (InputStream input = SubscriptionRepository.class.getResourceAsStream("/schema.sql")) {
            if (input == null) {
                throw new IOException("schema.sql was not found");
            }

            String schema = new String(input.readAllBytes(), StandardCharsets.UTF_8);

            try (Connection connection = DriverManager.getConnection(jdbcUrl)) {
                for (String command : schema.split(";")) {
                    if (!command.isBlank()) {
                        try (PreparedStatement statement = connection.prepareStatement(command)) {
                            statement.execute();
                        }
                    }
                }
            }
        } catch (IOException | SQLException e) {
            throw new DataAccessException("Could not initialize the database", e);
        }
    }

    public void save(String email, String phone, Subscription subscription) {
        try (Connection connection = DriverManager.getConnection(jdbcUrl)) {
            connection.setAutoCommit(false);

            try {
                insertSubscription(connection, email, phone, subscription);
                insertOptions(connection, email, subscription.getOptions());
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not save subscription for " + email, e);
        }
    }

    private void insertSubscription(
            Connection connection, String email, String phone, Subscription subscription
    ) throws SQLException {
        String sql = """
                INSERT INTO subscriptions (
                    email, phone, owner_name, sub_type, plan_name, base_price,
                    promo_code, promo_discount, promo_expiration_date,
                    additional_promo_codes, additional_promo_discounts,
                    additional_promo_expiration_dates, licenses_count
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        String type;
        if (subscription instanceof UserSubscription) {
            type = "USER";
        } else if (subscription instanceof CorporateSubscription) {
            type = "CORPORATE";
        } else {
            throw new IllegalArgumentException("Unsupported subscription type");
        }

        List<PromoCode> promos = subscription.getAppliedPromos();
        List<PromoCode> additionalPromos = promos.subList(
                Math.min(1, promos.size()), promos.size()
        );

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            statement.setString(2, phone);
            statement.setString(3, subscription.getOwnerName());
            statement.setString(4, type);
            statement.setString(5, subscription.getPlanName());
            statement.setDouble(6, subscription.getBasePrice());

            if (promos.isEmpty()) {
                statement.setNull(7, Types.VARCHAR);
                statement.setNull(8, Types.DOUBLE);
                statement.setNull(9, Types.DATE);
            } else {
                PromoCode firstPromo = promos.get(0);
                statement.setString(7, firstPromo.getCode());
                statement.setDouble(8, firstPromo.getDiscount());
                statement.setDate(9, Date.valueOf(firstPromo.getExpirationDate()));
            }

            setArray(statement, 10, "VARCHAR", additionalPromos.stream()
                    .map(PromoCode::getCode)
                    .toArray(String[]::new));

            setArray(statement, 11, "DOUBLE", additionalPromos.stream()
                    .map(PromoCode::getDiscount)
                    .toArray(Double[]::new));

            setArray(statement, 12, "DATE", additionalPromos.stream()
                    .map(promo -> Date.valueOf(promo.getExpirationDate()))
                    .toArray(Date[]::new));

            if (subscription instanceof CorporateSubscription corporate) {
                statement.setInt(13, corporate.getLicensesCount());
            } else {
                statement.setNull(13, Types.INTEGER);
            }
            statement.executeUpdate();
        }
    }

    private void setArray(PreparedStatement statement, int index, String type, Object[] values)
            throws SQLException {
        if (values.length == 0) {
            statement.setNull(index, Types.ARRAY);
            return;
        }

        Array array = statement.getConnection().createArrayOf(type, values);
        try {
            statement.setArray(index, array);
        } finally {
            array.free();
        }
    }

    private void insertOptions(Connection connection, String email, List<Option> options)
            throws SQLException {
        String sql = """
                INSERT INTO subscription_options (subscription_email, option_name, option_price)
                VALUES (?, ?, ?)
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (Option option : options) {
                statement.setString(1, email);
                statement.setString(2, option.getName());
                statement.setDouble(3, option.getPrice());
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    public Optional<Subscription> findByEmail(String email) {
        String sql = "SELECT * FROM subscriptions WHERE email = ?";

        try (Connection connection = DriverManager.getConnection(jdbcUrl);
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);

            try (ResultSet row = statement.executeQuery()) {
                if (row.next()) {
                    return Optional.of(readSubscription(connection, row));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load subscription for " + email, e);
        }
    }

    public record CustomerContact(String email, String phone) {
    }

    public List<CustomerContact> findFirstThreeContacts() {
        String sql = """
                SELECT email, phone
                FROM subscriptions
                ORDER BY email
                FETCH FIRST 3 ROWS ONLY
                """;

        List<CustomerContact> contacts = new ArrayList<>();

        try (Connection connection = DriverManager.getConnection(jdbcUrl);
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rows = statement.executeQuery()) {

            while (rows.next()) {
                contacts.add(new CustomerContact(
                        rows.getString("email"),
                        rows.getString("phone")
                ));
            }

            return contacts;
        } catch (SQLException e) {
            throw new DataAccessException("Could not load customer contacts", e);
        }
    }
    public List<Subscription> findAll() {
        String sql = "SELECT * FROM subscriptions ORDER BY email";
        List<Subscription> subscriptions = new ArrayList<>();

        try (Connection connection = DriverManager.getConnection(jdbcUrl);
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                subscriptions.add(readSubscription(connection, rows));
            }
            return subscriptions;
        } catch (SQLException e) {
            throw new DataAccessException("Could not load subscriptions", e);
        }
    }

    private Subscription readSubscription(Connection connection, ResultSet row)
            throws SQLException {
        String owner = row.getString("owner_name");
        double price = row.getDouble("base_price");

        Subscription subscription = switch (row.getString("sub_type")) {
            case "USER" -> new UserSubscription(owner, price);
            case "CORPORATE" -> new CorporateSubscription(
                    owner, price, Math.max(1, row.getInt("licenses_count"))
            );
            default -> throw new SQLException("Unknown subscription type");
        };

        subscription.setEmail(row.getString("email"));
        subscription.setPhone(row.getString("phone"));
        String plan = row.getString("plan_name");
        subscription.setPlanName(switch (plan) {
            case "USER", "CORPORATE" -> "STANDARD";
            default -> plan;
        });

        String firstPromoCode = row.getString("promo_code");
        if (firstPromoCode != null) {
            subscription.addPromo(new PromoCode(
                    firstPromoCode,
                    row.getDouble("promo_discount"),
                    row.getObject("promo_expiration_date", LocalDate.class)
            ));
        }

        Object[] codes = readArray(row, "additional_promo_codes");
        Object[] discounts = readArray(row, "additional_promo_discounts");
        Object[] dates = readArray(row, "additional_promo_expiration_dates");

        for (int i = 0; i < codes.length; i++) {
            subscription.addPromo(new PromoCode(
                    (String) codes[i],
                    ((Number) discounts[i]).doubleValue(),
                    LocalDate.parse(dates[i].toString())
            ));
        }

        String sql = """
                SELECT option_name, option_price
                FROM subscription_options
                WHERE subscription_email = ?
                ORDER BY id
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, row.getString("email"));

            try (ResultSet options = statement.executeQuery()) {
                while (options.next()) {
                    subscription.addOption(new Option(
                            options.getString("option_name"),
                            options.getDouble("option_price")
                    ));
                }
            }
        }

        return subscription;
    }

    private Object[] readArray(ResultSet row, String column) throws SQLException {
        Array array = row.getArray(column);
        if (array == null) {
            return new Object[0];
        }

        try {
            return (Object[]) array.getArray();
        } finally {
            array.free();
        }
    }
}