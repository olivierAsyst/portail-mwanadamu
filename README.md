# Portail Communautaire RDC — API Spring Boot 4.0.5

## Module Utilisateur — Architecture complète

---

### Structure du module User

```
src/main/java/cd/asso/portail/
├── user/
│   ├── model/
│   │   ├── Utilisateur.java        ← Entité JPA + UserDetails Spring Security 7
│   │   └── Role.java               ← Enum ADMIN | MODERATEUR | MEMBRE | LECTEUR
│   ├── dto/
│   │   └── UserDto.java            ← Records Java 21 : Login/Inscription/Profil/Admin
│   ├── repository/
│   │   └── UserRepository.java     ← Spring Data JPA + requêtes @Query optimisées
│   ├── mapper/
│   │   └── UserMapper.java         ← MapStruct Entity ↔ DTO (zéro reflection)
│   ├── service/
│   │   ├── JwtService.java         ← Génération/Validation JWT (JJWT 0.12.x)
│   │   ├── UserDetailsServiceImpl.java ← Spring Security UserDetailsService
│   │   ├── UserService.java        ← Inscription, profil, admin, reset password
│   │   └── AuthService.java        ← Login, refresh token, profil connecté
│   └── controller/
│       ├── AuthController.java     ← /auth/* (publics + profil connecté)
│       └── UserController.java     ← /admin/users/* (ADMIN uniquement)
├── config/
│   ├── SecurityConfig.java         ← Spring Security 7 + DaoAuthenticationProvider
│   ├── JwtAuthenticationFilter.java← Filtre JWT par requête (OncePerRequestFilter)
│   ├── GlobalExceptionHandler.java ← ProblemDetail RFC 7807
│   ├── WebConfig.java              ← CORS + Spring Data Page sérialisation
│   └── AsyncConfig.java            ← ThreadPool pour @Async (mails)
└── db/migration/
    ├── V1__init_portail_communautaire.sql ← Schéma initial
    └── V2__add_user_security_fields.sql   ← Champs sécurité utilisateurs
```

---

### Endpoints REST

#### Auth publics

| Méthode | URL                                | Corps / Param           | Réponse            |
|---------|-------------------------------------|-------------------------|--------------------|
| POST    | `/api/auth/login`                   | `LoginRequest`          | `LoginResponse`    |
| POST    | `/api/auth/inscription`             | `InscriptionRequest`    | `UtilisateurDto`   |
| POST    | `/api/auth/refresh`                 | Header `X-Refresh-Token`| `LoginResponse`    |
| GET     | `/api/auth/verifier-email?token=`   | —                       | `MessageResponse`  |
| POST    | `/api/auth/reset-password`          | `ResetPasswordDemande`  | `MessageResponse`  |
| POST    | `/api/auth/reset-password/confirmer`| `ResetPasswordConfirmation` | `MessageResponse` |

#### Profil connecté (Bearer token requis)

| Méthode | URL                          | Corps                 | Réponse           |
|---------|------------------------------|-----------------------|-------------------|
| GET     | `/api/auth/me`               | —                     | `UtilisateurDto`  |
| PATCH   | `/api/auth/me`               | `ProfilUpdateRequest` | `ProfilDto`       |
| POST    | `/api/auth/me/changer-password` | `ChangePasswordRequest` | `MessageResponse` |

#### Admin — Gestion utilisateurs (ADMIN uniquement)

| Méthode | URL                               | Description                      |
|---------|-----------------------------------|----------------------------------|
| GET     | `/api/admin/users`                | Liste paginée avec filtres        |
| GET     | `/api/admin/users/{id}`           | Détail complet                    |
| POST    | `/api/admin/users`                | Créer (email validé directement) |
| PATCH   | `/api/admin/users/{id}`           | Mise à jour partielle             |
| PATCH   | `/api/admin/users/{id}/toggle-actif` | Activer / désactiver           |
| PATCH   | `/api/admin/users/{id}/role`      | Changer le rôle                  |
| PATCH   | `/api/admin/users/{id}/deverrouiller` | Déverrouiller compte bloqué  |
| DELETE  | `/api/admin/users/{id}`           | Supprimer                        |
| GET     | `/api/admin/users/stats`          | Statistiques                     |

---

### Sécurité

**Anti-brute force** : après 5 échecs consécutifs, le compte est verrouillé 30 minutes.
Déverrouillage automatique (isAccountNonLocked() vérifie `verrouilleLE + 30min`)
ou manuel via `PATCH /api/admin/users/{id}/deverrouiller`.

**Reset password** : token UUID valable 1h, envoyé par email, invalidé après usage.

**Vérification email** : token UUID envoyé à l'inscription, compte activé au clic.

**JWT** : access token 24h + refresh token 7j. Le refresh token ne contient pas
les claims métier (rôle, zone) — uniquement `sub` et `type=refresh`.

---

### Flux d'inscription (diagramme simplifié)

```
PWA Angular              API Spring Boot 4             PostgreSQL
    │                          │                            │
    │── POST /auth/inscription ─►                          │
    │                          │── INSERT utilisateurs ────►│
    │                          │   (emailVerifie=false)     │
    │                          │── @Async envoyerEmail ───► Mail
    │◄── 201 UtilisateurDto ───│                            │
    │                          │                            │
    │  [utilisateur clique lien email]                      │
    │── GET /auth/verifier-email?token= ──────────────────►│
    │                          │── UPDATE emailVerifie=true ►│
    │◄── 200 MessageResponse ──│                            │
    │                          │                            │
    │── POST /auth/login ──────►                           │
    │                          │── SELECT utilisateurs ────►│
    │                          │   (vérifie BCrypt + enabled)│
    │◄── 200 LoginResponse ────│                            │
    │    (access + refresh JWT)│                            │
```

---

### Démarrage rapide

```bash
# 1. PostgreSQL + PostGIS
docker run -d \
  --name portail_db \
  -e POSTGRES_DB=portail_rdc \
  -e POSTGRES_USER=portail \
  -e POSTGRES_PASSWORD=dev123 \
  -p 5432:5432 \
  postgis/postgis:15-3.4-alpine

# 2. Variables d'environnement minimales
export DB_PASSWORD=dev123
export JWT_SECRET=dev-secret-minimum-32-chars-obligatoire

# 3. Démarrer (Flyway crée le schéma automatiquement)
mvn spring-boot:run -Dspring.profiles.active=dev

# 4. Tester l'inscription
curl -X POST http://localhost:8080/api/auth/inscription \
  -H "Content-Type: application/json" \
  -d '{"username":"bagule","email":"bagule@asso.cd",
       "password":"Secure@1234!","zone":"uvira"}'

# 5. Se connecter
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"Admin1234!"}'

# 6. Swagger UI
open http://localhost:8080/api/swagger-ui.html
```

---

### Rôles et permissions résumées

| Action                    | LECTEUR | MEMBRE | MODERATEUR | ADMIN |
|---------------------------|---------|--------|------------|-------|
| Lire l'annuaire public    | ✓       | ✓      | ✓          | ✓     |
| Soumettre une entrée      | ✗       | ✓      | ✓          | ✓     |
| Faire un signalement      | ✓       | ✓      | ✓          | ✓     |
| Modérer l'annuaire        | ✗       | ✗      | ✓          | ✓     |
| Traiter les signalements  | ✗       | ✗      | ✓          | ✓     |
| Envoyer des SMS           | ✗       | ✗      | ✓          | ✓     |
| Gérer les utilisateurs    | ✗       | ✗      | ✗          | ✓     |
| Voir les stats admin      | ✗       | ✗      | ✓          | ✓     |
