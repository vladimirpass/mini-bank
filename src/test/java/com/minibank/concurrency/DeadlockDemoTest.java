package com.minibank.concurrency;

import com.minibank.model.Account;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Arrays;
import java.util.concurrent.locks.ReentrantLock;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertFalse;

class DeadlockDemoTest {

    @Test
    void testDeadlock() throws InterruptedException {
        Account accountA = new Account(1L, 1L, "1111111111", new BigDecimal("1000.00"));
        Account accountB = new Account(2L, 2L, "2222222222", new BigDecimal("1000.00"));

        ReentrantLock lockA = new ReentrantLock();
        ReentrantLock lockB = new ReentrantLock();

        DeadlockDemo demo = new DeadlockDemo();

        BigDecimal amount = new BigDecimal("100.00");

        Thread firstThread = new Thread(() -> {
            try {
                demo.transfer(accountA, accountB, amount, lockA, lockB);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "Поток-1");

        Thread secondThread = new Thread(() -> {
            try {
                demo.transfer(accountB, accountA, amount, lockB, lockA);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "Поток-2");

        ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();

        firstThread.start();
        secondThread.start();

        try {
            await().atMost(Duration.ofSeconds(5)).until(() -> {
                long[] deadlockedThreads = threadMXBean.findDeadlockedThreads();

                return deadlockedThreads != null
                        && Arrays.stream(deadlockedThreads)
                        .anyMatch(id -> id == firstThread.threadId())
                        && Arrays.stream(deadlockedThreads)
                        .anyMatch(id -> id == secondThread.threadId());
            });

            System.out.println("Обнаружен Deadlock!");
            System.out.println("Поток-1 ожидает освобождения счёта 2");
            System.out.println("Поток-2 ожидает освобождения счёта 1");
            System.out.println("Встречные переводы заблокированы");

        } finally {
            firstThread.interrupt();
            secondThread.interrupt();

            firstThread.join(2000);
            secondThread.join(2000);
        }

        assertFalse(firstThread.isAlive());
        assertFalse(secondThread.isAlive());

        System.out.println("Потоки завершены");
    }
}