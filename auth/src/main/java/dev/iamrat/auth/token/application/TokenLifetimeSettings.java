package dev.iamrat.auth.token.application;

public interface TokenLifetimeSettings {
    long accessTokenValidityMinutes();

    long refreshTokenValidityDays();
}
