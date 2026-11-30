package dev.iamrat.auth.login.application;

public interface LoginAttemptLimiter {

    LoginAttemptDecision evaluate(LoginAttemptEvaluation evaluation);

    LoginFailureDecision recordFailure(String normalizedUsername, String clientIp);

    void clearFailure(String normalizedUsername, String clientIp);
}
