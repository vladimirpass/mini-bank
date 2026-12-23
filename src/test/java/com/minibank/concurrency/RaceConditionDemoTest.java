package com.minibank.concurrency;

import com.minibank.model.Account;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RaceConditionDemoTest {

    private static final int THREAD_COUNT = 50;
    private static final int OPERATIONS = 10_000;

    @Test
    void testRaceCondition() throws Exception {
        BigDecimal initialBalance = new BigDecimal("1000000.00");
        BigDecimal amount = new BigDecimal("1.00");

        Account account = new Account(1L, 1L, "1234567890", initialBalance);

        RaceConditionDemo demo = new RaceConditionDemo(account);
        CountDownLatch ready = new CountDownLatch(THREAD_COUNT);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<?>> futures = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(THREAD_COUNT)) {
            for (int i = 0; i < THREAD_COUNT; i++) {
                boolean deposit = i % 2 == 0;

                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();

                    for (int j = 0; j < OPERATIONS; j++) {
                        if (deposit) {
                            demo.deposit(amount);
                        } else {
                            demo.withdraw(amount);
                        }
                    }
                    return null;
                }));
            }

            try {
                assertTrue(ready.await(10, TimeUnit.SECONDS));
            } finally {
                start.countDown();
            }

            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        }

        BigDecimal actualBalance = account.getBalance();

        System.out.println("Количество потоков: " + THREAD_COUNT);
        System.out.println("Операций на поток: " + OPERATIONS);
        System.out.println("Всего операций: " + THREAD_COUNT * OPERATIONS);
        System.out.println("Начальный баланс: " + initialBalance);
        System.out.println("Ожидаемый баланс: " + initialBalance);
        System.out.println("Фактический баланс: " + actualBalance);
        System.out.println("Расхождение: " + actualBalance.subtract(initialBalance).abs());

        assertEquals(initialBalance, actualBalance);
    }
}