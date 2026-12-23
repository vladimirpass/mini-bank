package com.minibank.concurrency;

public class VolatileDemo {

    private volatile boolean running = true;

    public void run() {
        while (running) {
            // Ожидание изменения флага
        }
    }

    public void stop() {
        running = false;
    }
}