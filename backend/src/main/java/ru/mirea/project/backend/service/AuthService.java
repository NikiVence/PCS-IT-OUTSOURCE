package ru.mirea.project.backend.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import ru.mirea.project.backend.domain.UserAccount;
import ru.mirea.project.backend.repository.UserAccountRepository;

@Service
public class AuthService {

    private final UserAccountRepository userAccounts;
    private final PasswordEncoder passwordEncoder;
    private final String dummyHash;

    public AuthService(UserAccountRepository userAccounts,
                       PasswordEncoder passwordEncoder) {
        this.userAccounts = userAccounts;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode("unavailable-account-password");
    }

    public boolean credentialsAreValid(String username, String password) {
        return authenticate(username, password) != null;
    }

    public UserAccount authenticate(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            return null;
        }
        UserAccount account = userAccounts.findByUsername(username).orElse(null);
        String hash = account == null || account.getPasswordHash() == null
                ? dummyHash : account.getPasswordHash();
        boolean matches = passwordEncoder.matches(password, hash);
        if (!matches || account == null || !account.isActive() || account.getPasswordHash() == null) {
            return null;
        }
        return account;
    }
}
