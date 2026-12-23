package com.minibank.concurrency;

import com.minibank.model.Account;

import java.math.BigDecimal;

public class RaceConditionDemo {

    private final Account account;

    public RaceConditionDemo(Account account) {
        this.account = account;
    }

    public synchronized void deposit(BigDecimal amount) {
        BigDecimal currentBalance = account.getBalance();
        account.changeBalance(currentBalance.add(amount));
    }

    public synchronized void withdraw(BigDecimal amount) {
        BigDecimal currentBalance = account.getBalance();
        account.changeBalance(currentBalance.subtract(amount));
    }
}