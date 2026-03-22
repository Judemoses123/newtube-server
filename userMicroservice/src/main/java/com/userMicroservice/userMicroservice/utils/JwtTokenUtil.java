package com.userMicroservice.userMicroservice.utils;

import com.userMicroservice.userMicroservice.dto.UserDto;
import com.userMicroservice.userMicroservice.entity.User;
import com.userMicroservice.userMicroservice.repositories.UserRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.Key;
import java.util.HashMap;
import java.util.Map;

@Component
public class JwtTokenUtil {

    private static final Logger log = LoggerFactory.getLogger(JwtTokenUtil.class);

    private final UserRepository userRepository;

    public JwtTokenUtil(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Value("${jwt.secret}")
    private String secret;

    public String getToken(User user) {
        Map<String, Object> map = new HashMap<>();
        map.put("userId", user.getUserId());
        map.put("name", user.getName());
        map.put("emailId", user.getEmailId());

        Key key = Keys.hmacShaKeyFor(secret.getBytes());
        return Jwts.builder()
                .setClaims(map)
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    public User getUser(String token) {
        Key key = Keys.hmacShaKeyFor(secret.getBytes());
        Claims body = Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();

        Long userId = ((Number) body.get("userId")).longValue();
        log.debug("Resolved userId from JWT");

        return userRepository.findById(userId).orElseThrow(
                () -> new RuntimeException("User not Found")
        );
    }
}
