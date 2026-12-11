package ma.fpl.authservice.controller;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import ma.fpl.authservice.configuration.RsaKeyProperties;
import ma.fpl.authservice.configuration.SecurityConfig;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Publie la cle PUBLIQUE au format JWKS (JSON Web Key Set).
 * Les APIs Filiere et Etudiant la telechargent pour verifier la signature des jetons.
 */
@RestController
public class JwkController {

    private final RsaKeyProperties rsaKeys;

    public JwkController(RsaKeyProperties rsaKeys) {
        this.rsaKeys = rsaKeys;
    }

    @GetMapping("/.well-known/jwks.json")
    public Map<String, Object> keys() {
        // Le Builder n'a JAMAIS recu la cle privee : impossible qu'elle fuite ici
        RSAKey publicJwk = new RSAKey.Builder(rsaKeys.publicKey())
                .keyID(SecurityConfig.KEY_ID)
                .build();
        return new JWKSet(publicJwk).toJSONObject();
    }
}
