package dev.iamrat.auth.register.presentation;

import dev.iamrat.auth.register.application.RegisterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/register")
@RequiredArgsConstructor
public class RegisterController {
    private final RegisterService registerService;
    
    @PostMapping
    public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        Long accountId = registerService.register(request.toCommand());
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(RegisterResponse.of(accountId, "회원가입이 완료되었습니다."));
    }
}
