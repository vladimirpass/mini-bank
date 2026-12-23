package com.minibank.concurrency;

import com.minibank.model.Account;

import java.math.BigDecimal;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.locks.ReentrantLock;

public class DeadlockDemo {

    private final ConcurrentMap<Long, ReentrantLock> locks =
            new ConcurrentHashMap<>();

    public void transfer(Account from, Account to, BigDecimal amount) throws InterruptedException {
        long firstId = Math.min(from.getId(), to.getId());
        long secondId = Math.max(from.getId(), to.getId());

        ReentrantLock firstLock = locks.computeIfAbsent(firstId, id -> new ReentrantLock());
        ReentrantLock secondLock = locks.computeIfAbsent(secondId, id -> new ReentrantLock());
        firstLock.lockInterruptibly();

        try {
            System.out.println(Thread.currentThread().getName() + " захватил блокировку счёта " + firstId);
            secondLock.lockInterruptibly();

            try {
                System.out.println(Thread.currentThread().getName() + " захватил блокировку счёта " + secondId);

                from.changeBalance(from.getBalance().subtract(amount));
                to.changeBalance(to.getBalance().add(amount));

                System.out.println("Перевод со счёта " + from.getId()
                        + " на счёт " + to.getId()
                        + " успешно выполнен");
            } finally {
                secondLock.unlock();
            }
        } finally {
            firstLock.unlock();
        }
    }
}