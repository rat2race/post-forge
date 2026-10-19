package dev.iamrat.study.infrastructure.extract;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** 변환 프로세스가 상한보다 큰 결과 파일을 쓰는 상황을 흉내 낸다. */
public final class BigOutputMain {

    private BigOutputMain() {
    }

    public static void main(String[] args) throws IOException {
        Files.write(Path.of(args[2]), new byte[(int) UploadedFileReader.MAX_OUTPUT_BYTES + 1]);
    }
}
