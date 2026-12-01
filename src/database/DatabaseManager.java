
package database;

import java.sql.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class DatabaseManager {

    private static final String DB_URL =
        "jdbc:sqlite:database/leaseflow.db";

    public DatabaseManager() {

        try {

            new File("database").mkdirs();

            try (Connection connection =
                     DriverManager.getConnection(DB_URL);
                 Statement statement = connection.createStatement()) {

                statement.executeUpdate(
                    "PRAGMA busy_timeout = 5000"
                );

                statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS leases (" +
                    "client_id TEXT PRIMARY KEY, " +
                    "ip_address TEXT UNIQUE NOT NULL, " +
                    "expiry_time INTEGER NOT NULL)"
                );
            }

            System.out.println("SQLite database initialized.");

        } catch (SQLException e) {

            throw new RuntimeException(
                "Database initialization failed", e
            );
        }
    }

    public synchronized void saveLease(
        String clientId,
        String ipAddress,
        long expiryTime
    ) {

        String sql =
            "INSERT OR REPLACE INTO leases " +
            "(client_id, ip_address, expiry_time) VALUES (?, ?, ?)";

        try (Connection connection =
                 DriverManager.getConnection(DB_URL);
             PreparedStatement statement =
                 connection.prepareStatement(sql)) {

            statement.setString(1, clientId);
            statement.setString(2, ipAddress);
            statement.setLong(3, expiryTime);

            statement.executeUpdate();

        } catch (SQLException e) {

            throw new RuntimeException("Could not save lease", e);
        }
    }

    public synchronized void deleteLease(String clientId) {

        String sql = "DELETE FROM leases WHERE client_id = ?";

        try (Connection connection =
                 DriverManager.getConnection(DB_URL);
             PreparedStatement statement =
                 connection.prepareStatement(sql)) {

            statement.setString(1, clientId);
            statement.executeUpdate();

        } catch (SQLException e) {

            throw new RuntimeException("Could not delete lease", e);
        }
    }

    public synchronized List<String[]> loadActiveLeases() {

        List<String[]> leases = new ArrayList<>();

        String sql =
            "SELECT client_id, ip_address, expiry_time " +
            "FROM leases WHERE expiry_time > ?";

        try (Connection connection =
                 DriverManager.getConnection(DB_URL);
             PreparedStatement statement =
                 connection.prepareStatement(sql)) {

            statement.setLong(1, System.currentTimeMillis());

            try (ResultSet results = statement.executeQuery()) {

                while (results.next()) {

                    leases.add(new String[] {
                        results.getString("client_id"),
                        results.getString("ip_address"),
                        results.getString("expiry_time")
                    });
                }
            }

        } catch (SQLException e) {

            throw new RuntimeException("Could not load leases", e);
        }

        return leases;
    }

    public synchronized void deleteExpiredLeases() {

        String sql = "DELETE FROM leases WHERE expiry_time <= ?";

        try (Connection connection =
                 DriverManager.getConnection(DB_URL);
             PreparedStatement statement =
                 connection.prepareStatement(sql)) {

            statement.setLong(1, System.currentTimeMillis());
            statement.executeUpdate();

        } catch (SQLException e) {

            throw new RuntimeException(
                "Could not remove expired leases", e
            );
        }
    }
}
