package dev.iamrat.study.infrastructure.extract;

/** 변환 프로세스가 멈춘 상황을 흉내 낸다. */
public final class SleepingMain {

    private SleepingMain() {
    }

    public static void main(String[] args) throws InterruptedException {
        Thread.sleep(60_000);
    }
}
