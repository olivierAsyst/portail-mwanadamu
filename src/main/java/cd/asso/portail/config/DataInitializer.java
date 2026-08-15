package cd.asso.portail.config;

import cd.asso.portail.user.model.Role;
import cd.asso.portail.user.model.Utilisateur;
import cd.asso.portail.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements ApplicationRunner {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.username:admin}")
    private String adminUsername;
    @Value("${app.admin.email:admin@portail.cd}")
    private String adminEmail;
    @Value("${app.admin.password:Admin@1234!}")
    private String adminPassword;
    @Value("${app.admin.nom-complet:Administrateur}")
    private String adminNomComplet;
    @Value("${app.admin.zone:uvira}")
    private String adminZone;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        boolean adminExiste = userRepository.findAll().stream()
                .anyMatch(u -> u.getRole() == Role.ADMIN);
        if (adminExiste) {
            log.info("[Init] Admin déjà présent.");
            return;
        }
        if (userRepository.existsByUsername(adminUsername)) {
            log.warn("[Init] Username '{}' déjà pris.", adminUsername);
            return;
        }
        Utilisateur admin = Utilisateur.builder()
                .username(adminUsername).email(adminEmail)
                .password(passwordEncoder.encode(adminPassword))
                .nomComplet(adminNomComplet).zone(adminZone)
                .role(Role.ADMIN).actif(true).emailVerifie(true)
                .compteVerrouille(false).tentativesEchec(0).build();
        userRepository.save(admin);
        log.info("[Init] ✅ Admin créé : {} / {} | ⚠ Changez le mot de passe en prod !",
                adminUsername, adminEmail);
    }
}
