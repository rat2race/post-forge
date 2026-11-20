package dev.iamrat.auth.login.application;

public interface LoginAttemptLimiter {

    LoginAttemptDecision evaluate(LoginAttemptEvaluation evaluation);

    LoginFailureDecision recordFailure(String normalizedUsername);

    void clearFailure(String normalizedUsername);
}
