package com.minibank.concurrency;

public class VolatileDemo {

    private boolean running = true;

    public void run() {
        while (running) {
            // Ожидание изменения флага
        }
    }

    public void stop() {
        running = false;
    }
}