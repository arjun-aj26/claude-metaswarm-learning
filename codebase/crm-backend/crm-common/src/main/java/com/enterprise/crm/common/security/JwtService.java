package com.enterprise.crm.common.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.interfaces.RSAPublicKey;
import java.text.ParseException;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class JwtService {

    private final JwtRevocationService revocationService;

    @Value("${crm.security.jwt.issuer}")
    private String issuer;

    @Value("${crm.security.jwt.audience}")
    private String audience;

    private RSAPublicKey rsaPublicKey;

    public void setRsaPublicKey(RSAPublicKey key) {
        this.rsaPublicKey = key;
    }

    public Optional<CrmPrincipal> validateAndExtract(String token) {
        try {
            SignedJWT jwt = SignedJWT.parse(token);

            if (!JWSAlgorithm.RS256.equals(jwt.getHeader().getAlgorithm())) {
                log.warn("JWT uses unexpected algorithm: {}", jwt.getHeader().getAlgorithm());
                return Optional.empty();
            }

            JWSVerifier verifier = new RSASSAVerifier(rsaPublicKey);
            if (!jwt.verify(verifier)) {
                log.warn("JWT signature verification failed");
                return Optional.empty();
            }

            JWTClaimsSet claims = jwt.getJWTClaimsSet();

            if (claims.getExpirationTime() == null || claims.getExpirationTime().before(new Date())) {
                log.debug("JWT expired");
                return Optional.empty();
            }

            if (!issuer.equals(claims.getIssuer())) {
                log.warn("JWT issuer mismatch: expected={}, got={}", issuer, claims.getIssuer());
                return Optional.empty();
            }

            String jti = claims.getJWTID();
            if (jti != null && revocationService.isRevoked(jti)) {
                log.debug("JWT is revoked: jti={}", jti);
                return Optional.empty();
            }

            return Optional.of(extractPrincipal(claims));
        } catch (ParseException e) {
            log.debug("JWT parse error: {}", e.getMessage());
            return Optional.empty();
        } catch (Exception e) {
            log.warn("JWT validation error", e);
            return Optional.empty();
        }
    }

    @SuppressWarnings("unchecked")
    private CrmPrincipal extractPrincipal(JWTClaimsSet claims) throws ParseException {
        UUID userId   = UUID.fromString(claims.getSubject());
        UUID tenantId = UUID.fromString(claims.getStringClaim("tenant_id"));
        String slug   = claims.getStringClaim("tenant_slug");
        String email  = claims.getStringClaim("email");
        String plan   = claims.getStringClaim("plan_tier");

        List<String> roleList = (List<String>) claims.getClaim("roles");
        List<String> permList = (List<String>) claims.getClaim("permissions");

        Set<String> roles = roleList != null ? new HashSet<>(roleList) : Collections.emptySet();
        Set<String> perms = permList != null ? new HashSet<>(permList) : Collections.emptySet();

        return new CrmPrincipal(userId, tenantId, slug, email, roles, perms, plan);
    }
}
