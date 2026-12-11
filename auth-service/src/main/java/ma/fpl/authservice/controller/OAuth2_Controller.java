package ma.fpl.authservice.controller;

import jakarta.validation.Valid;
import ma.fpl.authservice.configuration.SecurityConfig;
import ma.fpl.authservice.dto.LoginRequest;
import ma.fpl.authservice.dto.RefreshRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class OAuth2_Controller {

    // Ces deux valeurs sont verifiees par filiere-service et etudiant-service
    public static final String ISSUER = "http://localhost:9000";
    public static final String AUDIENCE = "faculte-api";

    private final AuthenticationManager authenticationManager;
    private final JwtEncoder jwtEncoder;
    private final JwtDecoder jwtDecoder;
    private final UserDetailsService userDetailsService;

    public OAuth2_Controller(AuthenticationManager authenticationManager,
                             JwtEncoder jwtEncoder,
                             JwtDecoder jwtDecoder,
                             UserDetailsService userDetailsService) {
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
        this.jwtDecoder = jwtDecoder;
        this.userDetailsService = userDetailsService;
    }

    // POST /api/auth/login
    @PostMapping("/login")
    public Map<String, String> login(@Valid @RequestBody LoginRequest request) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        } catch (AuthenticationException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Nom d'utilisateur ou mot de passe incorrect");
        }

        String username = authentication.getName();
        List<String> roles = extraireRoles(authentication.getAuthorities());

        return Map.of(
                "access_token", creerAccessToken(username, roles),
                "refresh_token", creerRefreshToken(username));
    }

    // POST /api/auth/refresh  (renomme : c'etait /refresh-token au TP2)
    @PostMapping("/refresh")
    public Map<String, String> refresh(@Valid @RequestBody RefreshRequest request) {
        Jwt jwt;
        try {
            jwt = jwtDecoder.decode(request.refreshToken());   // verifie signature + expiration
        } catch (JwtException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token invalide ou expire");
        }

        if (!"refresh".equals(jwt.getClaimAsString("type"))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Un refresh token est requis");
        }

        UserDetails user;
        try {
            user = userDetailsService.loadUserByUsername(jwt.getSubject());
        } catch (UsernameNotFoundException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Utilisateur inconnu");
        }

        List<String> roles = extraireRoles(user.getAuthorities());

        // Nouvelle paire : un nouvel access token ET un nouveau refresh token
        return Map.of(
                "access_token", creerAccessToken(user.getUsername(), roles),
                "refresh_token", creerRefreshToken(user.getUsername()));
    }

    private List<String> extraireRoles(Collection<? extends GrantedAuthority> authorities) {
        return authorities.stream()
                .map(GrantedAuthority::getAuthority)
                .map(a -> a.replace("ROLE_", ""))      // ROLE_ADMIN devient ADMIN
                .toList();
    }

    private String creerAccessToken(String username, List<String> roles) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(username)
                .audience(List.of(AUDIENCE))
                .issuedAt(now)
                .expiresAt(now.plus(15, ChronoUnit.MINUTES))
                .id(UUID.randomUUID().toString())
                .claim("type", "access")
                .claim("roles", roles)
                .build();
        return signer(claims);
    }

    private String creerRefreshToken(String username) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(username)
                .audience(List.of(AUDIENCE))
                .issuedAt(now)
                .expiresAt(now.plus(7, ChronoUnit.DAYS))
                .id(UUID.randomUUID().toString())
                .claim("type", "refresh")
                .build();
        return signer(claims);
    }

    private String signer(JwtClaimsSet claims) {
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256)
                .keyId(SecurityConfig.KEY_ID)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
