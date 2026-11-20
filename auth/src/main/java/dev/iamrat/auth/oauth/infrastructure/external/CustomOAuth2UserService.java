package dev.iamrat.auth.oauth.infrastructure.external;

import dev.iamrat.auth.account.domain.Account;
import dev.iamrat.auth.oauth.application.OAuth2AccountService;
import dev.iamrat.auth.oauth.application.OAuth2UserProfile;
import dev.iamrat.auth.security.infrastructure.principal.AccountAuthorityMapper;
import dev.iamrat.auth.security.infrastructure.principal.CustomOAuth2User;
import dev.iamrat.auth.support.error.AuthErrorCode;
import dev.iamrat.core.global.error.ErrorCode;
import dev.iamrat.core.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;


// 트랜잭션을 걸지 않는다. userinfo 호출 동안 DB 커넥션을 잡지 않고, 동시 가입 충돌 뒤 재조회가 실패한 트랜잭션이 아닌 새 트랜잭션에서 돈다.
@RequiredArgsConstructor
@Service
@Slf4j
public class CustomOAuth2UserService extends DefaultOAuth2UserService {
    private final OAuth2AccountService oAuth2AccountService;
    
    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User oAuth2User = loadOAuth2User(userRequest);
        
        String registrationId = userRequest.getClientRegistration().getRegistrationId();
        OAuth2UserProfile userProfile = getUserProfile(registrationId, oAuth2User);
        
        String provider = registrationId.toUpperCase();
        Account account = getOrCreateAccount(provider, userProfile);
        if (!account.isActive()) {
            throw oauth2AuthenticationException(AuthErrorCode.ACCOUNT_NOT_ACTIVE);
        }
        
        log.info("OAuth2 로그인: provider={}, accountId={}", account.getProvider(), account.getId());
        
        return new CustomOAuth2User(
            account.getId(),
            oAuth2User.getAttributes(),
            AccountAuthorityMapper.toAuthorities(account)
        );
    }
    
    private Account getOrCreateAccount(String provider, OAuth2UserProfile userProfile) {
        try {
            return oAuth2AccountService.getOrCreateAccount(provider, userProfile);
        } catch (CustomException exception) {
            throw oauth2AuthenticationException(exception.getErrorCode());
        }
    }

    protected OAuth2User loadOAuth2User(OAuth2UserRequest oAuth2UserRequest) {
        return super.loadUser(oAuth2UserRequest);
    }
    
    private OAuth2UserProfile getUserProfile(String registrationId, OAuth2User oAuth2User) {
        return switch (registrationId) {
            case "google" -> new GoogleUserInfo(oAuth2User.getAttributes());
            case "naver" -> new NaverUserInfo(oAuth2User.getAttributes());
            case "kakao" -> new KakaoUserInfo(oAuth2User.getAttributes());
            default -> throw oauth2AuthenticationException(AuthErrorCode.OAUTH_PROVIDER_NOT_SUPPORTED);
        };
    }

    private OAuth2AuthenticationException oauth2AuthenticationException(ErrorCode errorCode) {
        OAuth2Error oAuth2Error = new OAuth2Error(errorCode.name(), errorCode.getMessage(), null);
        return new OAuth2AuthenticationException(oAuth2Error, errorCode.getMessage());
    }
}
