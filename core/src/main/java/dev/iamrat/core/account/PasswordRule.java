package dev.iamrat.core.account;

public final class PasswordRule {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 72;
    public static final String PATTERN = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]+$";
    public static final String LENGTH_MESSAGE = "비밀번호는 8~72자여야 합니다";
    public static final String PATTERN_MESSAGE = "비밀번호는 대소문자, 숫자, 특수문자를 포함해야 합니다";

    private PasswordRule() {
    }
}
