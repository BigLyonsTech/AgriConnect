package com.agriconnect.auth.service;

import com.agriconnect.auth.entity.Organization;
import com.agriconnect.auth.entity.Role;
import com.agriconnect.auth.entity.User;
import com.agriconnect.auth.repository.OrganizationRepository;
import com.agriconnect.auth.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

/**
 * Creates the platform admin at startup from PLATFORM_ADMIN_EMAIL and
 * PLATFORM_ADMIN_PASSWORD. There is no other way to get the role.
 */
@Component
public class PlatformAdminSetup implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PlatformAdminSetup.class);
    static final int MIN_PASSWORD_LENGTH = 12;

    private final String email;
    private final String password;
    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final PasswordEncoder passwordEncoder;

    public PlatformAdminSetup(@Value("${app.platform-admin.email:}") String email,
                              @Value("${app.platform-admin.password:}") String password,
                              UserRepository userRepository, OrganizationRepository organizationRepository,
                              PasswordEncoder passwordEncoder) {
        this.email = email.trim().toLowerCase(Locale.ROOT);
        this.password = password;
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isEmpty()) {
            return;
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            // Never promote an existing account: sign-up does not verify email
            // addresses, so anyone could have registered this one first.
            boolean alreadyAdmin = userRepository.findByEmail(email)
                    .filter(u -> u.getRole() == Role.PLATFORM_ADMIN).isPresent();
            if (!alreadyAdmin) {
                log.error("No platform admin was created: PLATFORM_ADMIN_EMAIL belongs to an ordinary account. Use another address.");
            }
            return;
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException("PLATFORM_ADMIN_PASSWORD must have at least " + MIN_PASSWORD_LENGTH + " characters");
        }

        // An organization of its own: joining an existing one would mix the admin into that tenant.
        String suffix = organizationRepository.existsBySlug("agriconnect-platform")
                ? " " + UUID.randomUUID().toString().substring(0, 8) : "";
        Organization organization = new Organization();
        organization.setName("AgriConnect Platform" + suffix);
        organization.setSlug("agriconnect-platform" + suffix.replace(' ', '-'));
        organization = organizationRepository.save(organization);

        User admin = new User();
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(password));
        admin.setFullName("Platform Admin");
        admin.setRole(Role.PLATFORM_ADMIN);
        admin.setOrganization(organization);
        userRepository.save(admin);
        log.info("Platform admin created");
    }
}
