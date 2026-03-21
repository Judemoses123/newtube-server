package com.userMicroservice.userMicroservice.service;

import com.userMicroservice.userMicroservice.dto.UserDto;
import com.userMicroservice.userMicroservice.entity.User;
import com.userMicroservice.userMicroservice.repositories.UserRepository;
import com.userMicroservice.userMicroservice.utils.BcryptUtil;
import com.userMicroservice.userMicroservice.utils.JwtTokenUtil;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final JwtTokenUtil jwtTokenUtil;
    private final S3Client s3Client;
    private final Environment env;
    private final String bucketName;
    private final String cloudFrontUrl;

    public AuthService(UserRepository userRepository,
                       JwtTokenUtil jwtTokenUtil,
                       S3Client s3Client, 
                       Environment env,
                       @org.springframework.beans.factory.annotation.Value("${AWS_S3_BUCKET:newtube-videos}") String bucketName,
                       @org.springframework.beans.factory.annotation.Value("${CLOUDFRONT_URL:https://d3bf5hxirreilw.cloudfront.net}") String cloudFrontUrl) {
        this.userRepository = userRepository;
        this.jwtTokenUtil = jwtTokenUtil;
        this.s3Client = s3Client;
        this.env = env;
        this.bucketName = bucketName;
        this.cloudFrontUrl = cloudFrontUrl;
    }

    // Helper method to create a standardized cookie
    private ResponseCookie createTokenCookie(String token, long maxAge) {
        // Check if "prod" profile is active
        boolean isProd = Arrays.asList(env.getActiveProfiles()).contains("prod");

        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from("token", token)
                .httpOnly(true)
                .path("/")
                .maxAge(maxAge);

        if (isProd) {
            // PROD: Different domains (app.com -> api.com)
            // Requires HTTPS and SameSite=None
            return builder
                    .secure(true)
                    .sameSite("None")
                    .build();
        } else {
            // DEV: Same domain (localhost:3000 -> localhost:8080)
            // Works on plain HTTP
            return builder
                    .secure(false)
                    .sameSite("Lax")
                    .build();
        }
    }

    // ========================
    // SIGNUP
    // ========================
    public ResponseEntity<Map<String, Object>> signup(UserDto userDto) {
        Map<String, Object> response = new HashMap<>();

        Optional<User> existingUser = userRepository.findByEmailId(userDto.getEmailId());
        if (existingUser.isPresent()) {
            response.put("status", "failed");
            response.put("message", "User already exists");
            return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
        }

        User user = new User(
                userDto.getName(),
                userDto.getEmailId(),
                BcryptUtil.hashPassword(userDto.getPassword())
        );

        userRepository.save(user);

        String token = jwtTokenUtil.getToken(user);
        ResponseCookie cookie = createTokenCookie(token, 86400); // 24h

        response.put("status", "success");
        response.put("message", "User created successfully");
        response.put("name", user.getName());

        return ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(response);
    }

    // ========================
    // LOGIN
    // ========================
    public ResponseEntity<Map<String, Object>> login(UserDto userDto) {
        Map<String, Object> response = new HashMap<>();

        Optional<User> userOpt = userRepository.findByEmailId(userDto.getEmailId());
        if (userOpt.isEmpty() || !BcryptUtil.verify(userDto.getPassword(), userOpt.get().getPassword())) {
            response.put("status", "failed");
            response.put("message", "Invalid credentials");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
        }

        User user = userOpt.get();
        String token = jwtTokenUtil.getToken(user);
        ResponseCookie cookie = createTokenCookie(token, 86400);

        response.put("status", "success");
        response.put("message", "Login successful");
        response.put("name", user.getName());

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(response);
    }

    // ========================
    // LOGOUT
    // ========================
    public ResponseEntity<Map<String, Object>> logout() {
        // Create a cookie with 0 maxAge to delete it from the browser
        ResponseCookie cookie = createTokenCookie("", 0);

        Map<String, Object> response = new HashMap<>();
        response.put("status", "success");
        response.put("message", "Logged out successfully");

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(response);
    }

    // ========================
    // GET USER (via Cookie)
    // ========================
    public ResponseEntity<Map<String, Object>> getUser(String token) {
        Map<String, Object> response = new HashMap<>();
        try {
            User user = jwtTokenUtil.getUser(token);
            response.put("status", "success");
            response.put("userId", user.getUserId());
            response.put("name", user.getName());
            response.put("emailId", user.getEmailId());
            response.put("channelPictureUrl", user.getChannelPictureUrl());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            response.put("status", "failed");
            response.put("message", "Invalid session");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
        }
    }

    // ========================
    // UPDATE USER
    // ========================
    public ResponseEntity<?> updateUser(String token, MultipartFile channelPicture, String name) {
        Map<String, Object> response = new HashMap<>();
        try {
            User user = jwtTokenUtil.getUser(token);

            if (channelPicture != null && !channelPicture.isEmpty()) {
                String s3Key = "users/" + user.getUserId() + "/avatar_" + System.currentTimeMillis();
                s3Client.putObject(PutObjectRequest.builder()
                                .bucket(bucketName)
                                .key(s3Key)
                                .contentType(channelPicture.getContentType())
                                .build(),
                        software.amazon.awssdk.core.sync.RequestBody.fromBytes(channelPicture.getBytes()));
                user.setChannelPictureUrl(cloudFrontUrl + "/" + s3Key);
            }

            if (name != null && !name.isBlank()) user.setName(name.trim());
            userRepository.save(user);

            response.put("status", "success");
            response.put("name", user.getName());
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Update failed");
        }
    }

    public ResponseEntity<Map<String, Object>> findUserById(Long userId) {
        Map<String, Object> response = new HashMap<>();
        return userRepository.findById(userId)
                .map(user -> {
                    response.put("status", "success");
                    response.put("name", user.getName());
                    response.put("channelPictureUrl", user.getChannelPictureUrl());
                    return ResponseEntity.ok(response);
                })
                .orElse(ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }
}