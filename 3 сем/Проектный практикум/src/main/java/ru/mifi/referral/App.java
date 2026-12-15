package ru.mifi.referral;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CountDownLatch;

public final class App {

    private static final Logger log = LoggerFactory.getLogger(App.class);

    private App() {
    }

    public static void main(String[] args) throws InterruptedException {
        int port = readIntEnv("PORT", 8080);
        String dbPath = System.getenv().getOrDefault("DB_PATH", "data/app.db");
        boolean seedDemo = Boolean.parseBoolean(System.getenv().getOrDefault("SEED_DEMO", "false"));

        for (String arg : args) {
            if (arg.equals("--seed-demo")) {
                seedDemo = true;
            } else if (arg.startsWith("--port=")) {
                port = parsePort(arg.substring("--port=".length()));
            } else if (arg.startsWith("--db=")) {
                dbPath = arg.substring("--db=".length());
            } else if (arg.equals("--help") || arg.equals("-h")) {
                printUsage();
                return;
            } else {
                System.err.println("Неизвестный аргумент: " + arg);
                printUsage();
                System.exit(1);
            }
        }

        ReferralApplication application = new ReferralApplication(dbPath);
        if (seedDemo) {
            boolean seeded = application.seedDemoData();
            log.info(seeded ? "Демонстрационные пользователи user1..user5 добавлены"
                    : "База уже содержит пользователей, демонстрационные данные не добавлялись");
        }
        application.start(port);
        log.info("Сервер запущен на порту {}, база данных: {}", port, dbPath);

        CountDownLatch shutdownLatch = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Остановка сервера");
            application.close();
            shutdownLatch.countDown();
        }));
        shutdownLatch.await();
    }

    private static int readIntEnv(String name, int defaultValue) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return parsePort(value.trim());
    }

    private static int parsePort(String raw) {
        try {
            int port = Integer.parseInt(raw);
            if (port < 0 || port > 65535) {
                throw new NumberFormatException("port out of range");
            }
            return port;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Некорректный порт: " + raw);
        }
    }

    private static void printUsage() {
        System.out.println("""
                Использование: java -jar referral-friends-service.jar [опции]
                  --port=<порт>   порт HTTP-сервера (по умолчанию 8080 или PORT)
                  --db=<путь>     путь к файлу SQLite (по умолчанию data/app.db или DB_PATH)
                  --seed-demo     добавить пользователей user1..user5 с кодами DEMO0001..DEMO0005
                """);
    }
}
