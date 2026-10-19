package dev.iamrat.study.infrastructure.extract;

import java.util.ArrayList;
import java.util.List;

/** 변환 프로세스가 압축 폭탄으로 메모리를 다 쓰는 상황을 흉내 낸다. */
public final class GreedyMain {

    private GreedyMain() {
    }

    public static void main(String[] args) {
        List<byte[]> hoard = new ArrayList<>();
        while (true) {
            hoard.add(new byte[16 * 1024 * 1024]);
        }
    }
}
