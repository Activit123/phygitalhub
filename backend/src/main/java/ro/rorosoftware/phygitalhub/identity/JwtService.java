package ro.rorosoftware.phygitalhub.identity;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

/**
 * Emite și verifică token-urile de acces (JWT semnat HS256 cu {@code PHYGITALHUB_JWT_SECRET}).
 * Token-ul spune doar cine e utilizatorul; rolul într-o firmă se verifică la fiecare cerere în baza de date.
 */
@Component
public class JwtService {

    public static final String CLAIM_EMAIL = "email";
    public static final String CLAIM_PLATFORM_ADMIN = "pa";
    private static final String ISSUER = "phygitalhub";
    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    private final Duration ttl;
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;

    public JwtService(@Value("${phygitalhub.jwt.secret:}") String secret,
                      @Value("${phygitalhub.jwt.ttl:PT12H}") Duration ttl) {
        byte[] bytes;
        if (secret == null || secret.isBlank()) {
            bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
            log.warn("PHYGITALHUB_JWT_SECRET nu e setat: folosesc o cheie temporară; sesiunile expiră la repornire.");
        } else {
            bytes = secret.getBytes(StandardCharsets.UTF_8);
            if (bytes.length < 32) {
                throw new IllegalStateException("PHYGITALHUB_JWT_SECRET trebuie să aibă cel puțin 32 de caractere");
            }
        }
        SecretKey key = new SecretKeySpec(bytes, "HmacSHA256");
        this.ttl = ttl;
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        NimbusJwtDecoder nimbus = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        nimbus.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        this.decoder = nimbus;
    }

    public IssuedToken issue(User user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(ttl);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim(CLAIM_EMAIL, user.getEmail())
                .claim(CLAIM_PLATFORM_ADMIN, user.isPlatformAdmin())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(token, expiresAt);
    }

    public JwtDecoder decoder() {
        return decoder;
    }

    public record IssuedToken(String token, Instant expiresAt) {
    }
}
