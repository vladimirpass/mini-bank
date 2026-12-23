package com.minibank.concurrency;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

class VolatileDemoTest {

    @Test
    void testVisibility() throws InterruptedException {
        VolatileDemo demo = new VolatileDemo();
        Thread worker = new Thread(demo::run);
        worker.setDaemon(true);
        worker.start();

        System.out.println("Рабочий поток запущен");
        System.out.println("Начальное значение running = true");
        Thread.sleep(500);

        demo.stop();

        System.out.println("Значение running изменено на false");
        worker.join(2000);

        if (worker.isAlive()) {
            System.out.println("Таймаут: поток продолжает работать");
        } else {
            System.out.println("Поток успешно завершён");
        }

        assertFalse(worker.isAlive(), "Поток не завершился за отведённое время");
    }
}