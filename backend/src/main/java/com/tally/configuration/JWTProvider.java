package com.tally.configuration;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.stereotype.Service;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Date;
import java.util.HashSet;
import java.util.List;


@Service
public class JWTProvider {
    private final SecretKey key;

    public JWTProvider(@Value("${app.jwt.secret}") String secret) {
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET must contain at least 32 bytes.");
        }
        this.key = Keys.hmacShaKeyFor(secretBytes);
    }

    public String generateToken(Authentication authentication)
    {
        Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();
        String roles = populateAuthorities(authorities);

        return Jwts.builder()
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 86400000))
                .claim("email",authentication.getName())
                .claim("authorities",roles)
                .signWith(key)
                .compact();
    }

    public String getEmailFromToken(String authorizationHeader)
    {
        return parseClaims(authorizationHeader).get("email", String.class);
    }

    public Authentication getAuthenticationFromToken(String authorizationHeader) {
        Claims claims = parseClaims(authorizationHeader);
        String email = claims.get("email", String.class);
        String authorities = claims.get("authorities", String.class);
        if (email == null || authorities == null) {
            throw new IllegalArgumentException("JWT is missing required claims.");
        }
        List<GrantedAuthority> grantedAuthorities =
                AuthorityUtils.commaSeparatedStringToAuthorityList(authorities);
        return new UsernamePasswordAuthenticationToken(email, null, grantedAuthorities);
    }

    private Claims parseClaims(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            throw new IllegalArgumentException("Authorization header must use the Bearer scheme.");
        }
        String token = authorizationHeader.substring(7).trim();
        if (token.isEmpty()) {
            throw new IllegalArgumentException("Bearer token is empty.");
        }
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String populateAuthorities(Collection<? extends GrantedAuthority> authorities)
    {
        HashSet<String> set = new HashSet<>();
        for(GrantedAuthority authority : authorities)
        {
            set.add(authority.getAuthority());
        }
        return String.join(",",set);
    }
}
