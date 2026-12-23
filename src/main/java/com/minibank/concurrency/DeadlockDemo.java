package com.minibank.concurrency;

import com.minibank.model.Account;

import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

public class DeadlockDemo {

    private final CountDownLatch ready = new CountDownLatch(2);

    public void transfer(Account from, Account to,
                         BigDecimal amount,
                         ReentrantLock fromLock,
                         ReentrantLock toLock) throws InterruptedException {

        fromLock.lockInterruptibly();

        try {
            System.out.println(Thread.currentThread().getName()
                    + " захватил блокировку счёта " + from.getId());

            ready.countDown();

            if (!ready.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Истекло время ожидания второго потока");
            }

            System.out.println(Thread.currentThread().getName()
                    + " ожидает блокировку счёта " + to.getId());

            toLock.lockInterruptibly();

            try {
                from.changeBalance(from.getBalance().subtract(amount));
                to.changeBalance(to.getBalance().add(amount));
            } finally {
                toLock.unlock();
            }

        } finally {
            fromLock.unlock();
        }
    }
}