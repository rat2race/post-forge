package dev.iamrat.study.infrastructure.extract;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** 변환 프로세스가 JSON으로 읽히지 않는 결과 파일을 쓰고 정상 종료하는 상황을 흉내 낸다. */
public final class BrokenOutputMain {

    private BrokenOutputMain() {
    }

    public static void main(String[] args) throws IOException {
        Files.writeString(Path.of(args[2]), "{\"text\":");
    }
}
