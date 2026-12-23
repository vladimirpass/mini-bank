package com.minibank.concurrency;

import com.minibank.model.Account;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class DeadlockDemoTest {

    @Test
    void testDeadlock() throws Exception {
        Account accountA = new Account(1L, 1L, "1111111111", new BigDecimal("1000.00"));
        Account accountB = new Account(2L, 2L, "2222222222", new BigDecimal("1000.00"));

        DeadlockDemo demo = new DeadlockDemo();
        BigDecimal amount = new BigDecimal("100.00");
        CyclicBarrier barrier = new CyclicBarrier(2);

        try (ExecutorService executor = Executors.newFixedThreadPool(2, Thread.ofPlatform().name("Поток-", 1).factory())) {
            Callable<Void> firstTransfer = () -> {
                barrier.await(3, TimeUnit.SECONDS);
                demo.transfer(accountA, accountB, amount);
                return null;
            };

            Callable<Void> secondTransfer = () -> {
                barrier.await(3, TimeUnit.SECONDS);
                demo.transfer(accountB, accountA, amount);
                return null;
            };

            List<Future<Void>> results = executor.invokeAll(List.of(firstTransfer, secondTransfer), 5, TimeUnit.SECONDS);
            for (Future<Void> result : results) {
                assertFalse(result.isCancelled(), "Превышено время ожидания перевода");
                result.get();
            }
        }

        System.out.println("Оба перевода успешно завершены");
        System.out.println("Deadlock не обнаружен");
        System.out.println("Баланс счёта 1: " + accountA.getBalance());
        System.out.println("Баланс счёта 2: " + accountB.getBalance());

        assertEquals(new BigDecimal("1000.00"), accountA.getBalance());
        assertEquals(new BigDecimal("1000.00"), accountB.getBalance());
    }
}