package ro.rorosoftware.phygitalhub.identity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Creează primul administrator de platformă la pornire, dacă nu există:
 * {@code PHYGITALHUB_ADMIN_EMAIL} și {@code PHYGITALHUB_ADMIN_PASSWORD}. Nu modifică un cont existent.
 */
@Component
public class BootstrapAdmin implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdmin.class);

    private final UserRepository users;
    private final IdentityService identity;
    private final String email;
    private final String password;

    public BootstrapAdmin(UserRepository users, IdentityService identity,
                          @Value("${phygitalhub.admin.email:}") String email,
                          @Value("${phygitalhub.admin.password:}") String password) {
        this.users = users;
        this.identity = identity;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            return;
        }
        if (users.findByEmail(User.normalizeEmail(email)).isPresent()) {
            return;
        }
        if (password.length() < 12) {
            throw new IllegalStateException("PHYGITALHUB_ADMIN_PASSWORD trebuie să aibă cel puțin 12 caractere");
        }
        identity.createUser(email, password, "Admin PhygitalHub", true);
        log.info("Am creat administratorul de platformă {}", User.normalizeEmail(email));
    }
}
