package ru.mifi.referral.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Единая точка доступа к SQLite.
 *
 * Все операции выполняются под одним lock и в транзакции. Это исключает гонки
 * при одновременных HTTP-запросах и гарантирует атомарность связанных изменений.
 */
public final class Database implements AutoCloseable {

    private final Connection connection;
    private final ReentrantLock lock = new ReentrantLock();

    public Database(String dbPath) {
        try {
            Path path = Path.of(dbPath).toAbsolutePath();
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            connection = DriverManager.getConnection("jdbc:sqlite:" + path);
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
                statement.execute("PRAGMA journal_mode = WAL");
                statement.execute("PRAGMA busy_timeout = 5000");
            }
        } catch (SQLException | IOException e) {
            throw new DataAccessException("Не удалось открыть базу данных: " + dbPath, e);
        }
    }

    public void initialize() {
        execute(connection -> {
            String schema = readSchema();
            try (Statement statement = connection.createStatement()) {
                for (String sql : schema.split(";")) {
                    String trimmed = sql.trim();
                    if (!trimmed.isEmpty()) {
                        statement.execute(trimmed);
                    }
                }
            }
            return null;
        });
    }

    public <T> T execute(SqlFunction<T> function) {
        lock.lock();
        try {
            connection.setAutoCommit(false);
            try {
                T result = function.apply(connection);
                connection.commit();
                return result;
            } catch (RuntimeException e) {
                rollbackQuietly();
                throw e;
            } catch (SQLException e) {
                rollbackQuietly();
                throw new DataAccessException("Ошибка выполнения SQL-запроса", e);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Ошибка управления транзакцией", e);
        } finally {
            lock.unlock();
        }
    }

    private void rollbackQuietly() {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // Основная ошибка будет выброшена выше.
        }
    }

    private String readSchema() {
        try (InputStream stream = Database.class.getClassLoader().getResourceAsStream("schema.sql")) {
            if (stream == null) {
                throw new IllegalStateException("Не найден ресурс schema.sql");
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать schema.sql", e);
        }
    }

    @Override
    public void close() {
        lock.lock();
        try {
            if (!connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Не удалось закрыть базу данных", e);
        } finally {
            lock.unlock();
        }
    }
}
