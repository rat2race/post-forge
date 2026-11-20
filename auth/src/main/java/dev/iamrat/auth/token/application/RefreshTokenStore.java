package dev.iamrat.auth.token.application;

public interface RefreshTokenStore {
    void validate(Long accountId, String requestToken);

    void save(Long accountId, String refreshToken);

    /**
     * 저장된 토큰이 currentToken일 때만 newToken으로 바꾼다. 확인과 교체가 한 번에 일어나 같은 토큰으로 동시에 온 요청 중 하나만 성공한다.
     */
    void rotate(Long accountId, String currentToken, String newToken);

    void delete(Long accountId);
}
