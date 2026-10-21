package dev.iamrat.study.infrastructure.extract;

import dev.iamrat.core.global.exception.CustomException;
import dev.iamrat.study.domain.StudySource;
import dev.iamrat.study.support.error.StudyErrorCode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 올린 파일에서 글자를 뽑는다. TXT·MD는 이 JVM에서 읽고, PDF·HWP·HWPX는 별도 JVM(ExtractMain)에서 읽는다.
 * 변환 프로세스는 힙 256MB와 30초로 묶는다. 넘으면 그 프로세스만 끝난다.
 * 압축 폭탄과 라이브러리의 무한 루프는 같은 JVM 안에서는 막을 수 없어서 이렇게 나눴다.
 * 외부 DTD·엔티티 접근도 그 JVM에서만 끈다.
 * 60만 자를 넘는 글자는 이 JVM의 메모리에 올리기 전에 거절한다. 변환 프로세스가 거절하고, 결과 파일과 텍스트 파일은 크기로 먼저 본다.
 */
@Slf4j
@Component
public class UploadedFileReader {

    static final long MAX_FILE_BYTES = 20L * 1024 * 1024;
    // 60만 자를 JSON으로 쓰면 글자마다 많아야 6바이트(제어 문자를 이스케이프한 꼴)다. 놓친 것을 더해도 이 안에 든다.
    static final long MAX_OUTPUT_BYTES = 8L * 1024 * 1024;
    // UTF-8은 UTF-16 글자 하나에 많아야 3바이트, MS949는 2바이트다. BOM 3바이트를 더한 것보다 크면 풀지 않아도 60만 자를 넘는다.
    private static final long MAX_TEXT_BYTES = 3L * StudySource.MAX_CONTENT_LENGTH + 3;
    // -XX:+ExitOnOutOfMemoryError로 끝난 JVM의 종료 코드.
    private static final int OUT_OF_MEMORY_EXIT = 3;
    private static final Set<String> CHILD_ENVIRONMENT = Set.of("LANG", "LC_ALL", "TZ");
    private static final ObjectMapper JSON = new ObjectMapper();

    private final String childMainClass;
    private final Duration timeout;
    private final Duration busyWait;
    // ponytail: 서버 전체에서 변환 하나. 인스턴스가 여럿이면 인스턴스마다 하나씩 돈다.
    private final Semaphore converting = new Semaphore(1);

    public UploadedFileReader() {
        this(ExtractMain.class.getName(), Duration.ofSeconds(30), Duration.ofSeconds(10));
    }

    UploadedFileReader(String childMainClass, Duration timeout, Duration busyWait) {
        this.childMainClass = childMainClass;
        this.timeout = timeout;
        this.busyWait = busyWait;
    }

    public ExtractedText read(String filename, byte[] bytes) {
        if (bytes.length > MAX_FILE_BYTES) {
            throw new CustomException(StudyErrorCode.FILE_TOO_LARGE);
        }
        FileFormat format = FileFormat.detect(filename, bytes);
        if (format == FileFormat.TEXT) {
            if (bytes.length > MAX_TEXT_BYTES) {
                throw new CustomException(StudyErrorCode.TEXT_TOO_LONG);
            }
            return PlainText.read(bytes);
        }
        if (!acquire()) {
            throw new CustomException(StudyErrorCode.CONVERSION_BUSY);
        }
        try {
            return convert(format, bytes);
        } finally {
            converting.release();
        }
    }

    private boolean acquire() {
        try {
            return converting.tryAcquire(busyWait.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private ExtractedText convert(FileFormat format, byte[] bytes) {
        Path input = null;
        Path output = null;
        Process process = null;
        try {
            input = Files.createTempFile("postforge-upload-", ".bin");
            output = Files.createTempFile("postforge-extract-", ".json");
            Files.write(input, bytes);
            ProcessBuilder builder = new ProcessBuilder(command(format, input, output))
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD);
            // 파서가 뚫려도 앱의 DB·JWT 비밀을 환경변수로 읽지 못하게 로캘과 시간대만 남긴다.
            builder.environment().keySet().retainAll(CHILD_ENVIRONMENT);
            process = builder.start();
            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly().waitFor();
                throw new CustomException(StudyErrorCode.CONVERSION_TIMEOUT);
            }
            if (process.exitValue() == OUT_OF_MEMORY_EXIT) {
                throw new CustomException(StudyErrorCode.CONVERSION_MEMORY_LIMIT);
            }
            if (process.exitValue() != 0) {
                log.warn("file conversion process failed. format={}, exit={}", format, process.exitValue());
                throw new CustomException(StudyErrorCode.UNREADABLE_FILE);
            }
            if (Files.size(output) > MAX_OUTPUT_BYTES) {
                log.warn("file conversion output over limit. format={}, bytes={}", format, Files.size(output));
                throw new CustomException(StudyErrorCode.TEXT_TOO_LONG);
            }
            return parse(format, Files.readAllBytes(output));
        } catch (IOException | JacksonException e) {
            log.warn("file conversion could not run. format={}, reason={}", format, e.getClass().getSimpleName());
            throw new CustomException(StudyErrorCode.UNREADABLE_FILE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CustomException(StudyErrorCode.CONVERSION_TIMEOUT);
        } finally {
            // 인터럽트처럼 정상 경로 밖으로 나가도 변환 프로세스를 남기지 않는다. 인터럽트 플래그가 서 있어 waitFor는 쓰지 않는다.
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }
            deleteQuietly(input);
            deleteQuietly(output);
        }
    }

    private static ExtractedText parse(FileFormat format, byte[] json) {
        JsonNode result = JSON.readTree(json);
        if (result.has("error")) {
            log.info("file conversion rejected. format={}, error={}, detail={}",
                format, result.get("error").asString(), result.path("detail").asString());
            throw new CustomException(StudyErrorCode.valueOf(result.get("error").asString()));
        }
        List<String> notes = new ArrayList<>();
        result.get("notes").forEach(note -> notes.add(note.asString()));
        return new ExtractedText(result.get("text").asString(), notes);
    }

    /** 이 앱을 띄운 방식에 맞춰 변환 프로세스를 띄운다. 클래스 경로는 지금 JVM의 것을 그대로 쓴다. */
    List<String> command(FileFormat format, Path input, Path output) {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        List<String> command = new ArrayList<>(List.of(java,
            "-Xmx256m", "-XX:+ExitOnOutOfMemoryError",
            // HWPX를 읽는 SAX 파서가 외부 DTD·엔티티를 따라가지 않게 한다. 앱 JVM이 아니라 이 JVM에서만 켠다.
            "-Djavax.xml.accessExternalDTD=", "-Djavax.xml.accessExternalSchema=",
            "-cp", System.getProperty("java.class.path")));
        if (launchedFromBootJar()) {
            // java -jar app.jar(실행 jar)로 띄우면 클래스가 BOOT-INF 안에 있어서 -cp만으로는 못 찾는다.
            command.add("-Dloader.main=" + childMainClass);
            command.add("org.springframework.boot.loader.launch.PropertiesLauncher");
        } else {
            command.add(childMainClass);
        }
        command.addAll(List.of(format.name(), input.toString(), output.toString()));
        return command;
    }

    private static boolean launchedFromBootJar() {
        return UploadedFileReader.class.getClassLoader().getClass().getName()
            .startsWith("org.springframework.boot.loader");
    }

    private static void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("temporary upload file was not deleted. path={}", path.getFileName());
        }
    }
}
