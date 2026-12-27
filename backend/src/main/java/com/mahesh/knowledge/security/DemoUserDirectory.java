package com.mahesh.knowledge.security;

import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class DemoUserDirectory {

    private record DemoAccount(String password, AuthenticatedUser user) {}

    private static final Map<String, DemoAccount> ACCOUNTS = Map.of(
            "analyst", new DemoAccount("analyst123",
                    new AuthenticatedUser("analyst", "Banking Compliance Analyst", "tenant-banking", "USER")),
            "admin", new DemoAccount("admin123",
                    new AuthenticatedUser("admin", "Banking Platform Admin", "tenant-banking", "ADMIN")),
            "engineer", new DemoAccount("engineer123",
                    new AuthenticatedUser("engineer", "Platform Staff Engineer", "tenant-engineering", "USER"))
    );

    public Optional<AuthenticatedUser> authenticate(String username, String password) {
        if (username == null || password == null) return Optional.empty();
        DemoAccount account = ACCOUNTS.get(username.trim().toLowerCase());
        if (account != null && account.password().equals(password)) {
            return Optional.of(account.user());
        }
        return Optional.empty();
    }
}
