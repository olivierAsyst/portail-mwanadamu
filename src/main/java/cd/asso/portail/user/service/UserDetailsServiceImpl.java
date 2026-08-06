package cd.asso.portail.user.service;

import cd.asso.portail.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implémentation UserDetailsService — Spring Security 7.
 * Chargée par Spring pour valider les credentials lors de l'authentification.
 * Supporte la connexion par username OU par email.
 */
@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserRepository repo;

    /**
     * Charge l'utilisateur par username OU email.
     * Spring Security appelle cette méthode avec le champ "username" du formulaire.
     * On supporte les deux pour plus de flexibilité.
     *
     * @param usernameOrEmail username ou email
     * @throws UsernameNotFoundException si non trouvé
     */
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String usernameOrEmail) throws UsernameNotFoundException {
        return repo.findByUsernameOrEmail(usernameOrEmail, usernameOrEmail)
            .orElseThrow(() ->
                new UsernameNotFoundException("Utilisateur non trouvé : " + usernameOrEmail)
            );
        // L'entité Utilisateur implémente UserDetails directement.
        // Spring Security appellera getAuthorities(), isEnabled(),
        // isAccountNonLocked(), etc. sur l'objet retourné.
    }
}
