package com.medtrack.userpharmacy.repository;

import com.medtrack.userpharmacy.domain.UserAccount;
import com.medtrack.userpharmacy.domain.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByEmailIgnoreCase(String email);
    List<UserAccount> findByRole(UserRole role);
}
