package dev.iamrat.auth.account.domain;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;

@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {
	@EntityGraph(attributePaths = "roles")
	Optional<Account> findByUsername(String username);

	@EntityGraph(attributePaths = "roles")
	Optional<Account> findWithRolesById(Long id);

	@Lock(LockModeType.PESSIMISTIC_READ)
	Optional<Account> findForShareById(Long id);

	boolean existsByUsername(String username);
	boolean existsByEmail(String email);
    boolean existsByNickname(String nickname);
    
    @EntityGraph(attributePaths = "roles")
    Optional<Account> findByProviderAndProviderId(String provider, String providerId);
}
