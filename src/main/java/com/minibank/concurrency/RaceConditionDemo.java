package com.minibank.concurrency;

import com.minibank.model.Account;

import java.math.BigDecimal;

public class RaceConditionDemo {

    private final Account account;

    public RaceConditionDemo(Account account) {
        this.account = account;
    }

    public void deposit(BigDecimal amount) {
        BigDecimal currentBalance = account.getBalance();
        account.changeBalance(currentBalance.add(amount));
    }

    public void withdraw(BigDecimal amount) {
        BigDecimal currentBalance = account.getBalance();
        account.changeBalance(currentBalance.subtract(amount));
    }
}