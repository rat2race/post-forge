package dev.iamrat.postforge.auth;

import dev.iamrat.postforge.common.BusinessException;
import dev.iamrat.postforge.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;

    // 앞선 검사는 흔한 중복을 구분된 코드로 막는다. 같은 값으로 동시에 들어온 요청은 UNIQUE 제약이 막고 409 CONFLICT가 된다.
    @Transactional
    public Long register(String username, String password, String nickname) {
        if (accountRepository.existsByUsername(username)) {
            throw new BusinessException(ErrorCode.DUPLICATE_USERNAME);
        }
        if (accountRepository.existsByNickname(nickname)) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
        }
        return accountRepository.save(new Account(username, passwordEncoder.encode(password), nickname)).getId();
    }

    // 아이디가 없든 비밀번호가 틀리든 같은 응답이다. 어느 쪽이 틀렸는지 알려 주면 가입된 아이디를 찾아낼 수 있다.
    @Transactional(readOnly = true)
    public String login(String username, String password) {
        Account account = accountRepository.findByUsername(username)
            .filter(found -> passwordEncoder.matches(password, found.getPassword()))
            .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));
        return jwtProvider.createToken(account.getId());
    }

    @Transactional(readOnly = true)
    public String getNickname(Long accountId) {
        return accountRepository.findById(accountId)
            .map(Account::getNickname)
            .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
    }
}
