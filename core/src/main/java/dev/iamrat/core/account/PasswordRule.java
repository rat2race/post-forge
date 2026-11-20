package dev.iamrat.core.account;

/**
 * 가입과 비밀번호 변경이 같이 쓰는 비밀번호 규칙. BCrypt는 72바이트까지만 받으므로 ASCII만 허용하는 패턴과 72자 상한을 함께 둔다.
 */
public final class PasswordRule {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 72;
    public static final String PATTERN = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]+$";
    public static final String LENGTH_MESSAGE = "비밀번호는 8~72자여야 합니다";
    public static final String PATTERN_MESSAGE = "비밀번호는 대소문자, 숫자, 특수문자를 포함해야 합니다";

    private PasswordRule() {
    }
}
