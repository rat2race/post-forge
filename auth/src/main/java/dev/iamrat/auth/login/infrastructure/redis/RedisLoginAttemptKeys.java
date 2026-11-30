package dev.iamrat.auth.login.infrastructure.redis;

final class RedisLoginAttemptKeys {

    private RedisLoginAttemptKeys() {
    }

    static String rateKey(String normalizedUsername, String clientIp) {
        return "auth:login:rate:user:" + normalizedUsername + ":" + clientIp;
    }

    static String ipRateKey(String clientIp) {
        return "auth:login:rate:ip:" + clientIp;
    }

    static String failureKey(String normalizedUsername, String clientIp) {
        return "auth:login:fail:" + normalizedUsername + ":" + clientIp;
    }

    static String lockKey(String normalizedUsername, String clientIp) {
        return "auth:login:lock:" + normalizedUsername + ":" + clientIp;
    }

    static String accountFailureKey(String normalizedUsername) {
        return "auth:login:fail:" + normalizedUsername;
    }

    static String accountLockKey(String normalizedUsername) {
        return "auth:login:lock:" + normalizedUsername;
    }
}
