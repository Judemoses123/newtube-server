package com.userMicroservice.userMicroservice.service;

import com.userMicroservice.userMicroservice.dto.UserDto;
import com.userMicroservice.userMicroservice.entity.User;
import com.userMicroservice.userMicroservice.repositories.UserRepository;
import com.userMicroservice.userMicroservice.utils.BcryptUtil;
import com.userMicroservice.userMicroservice.utils.JwtTokenUtil;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.util.HashMap;
import java.util.Optional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final JwtTokenUtil jwtTokenUtil;
    private final S3Client s3Client;

    public AuthService(UserRepository userRepository,
                       JwtTokenUtil jwtTokenUtil,
                       S3Client s3Client) {
        this.userRepository = userRepository;
        this.jwtTokenUtil = jwtTokenUtil;
        this.s3Client = s3Client;
    }

    // ========================
    // SIGNUP
    // ========================
    public ResponseEntity<HashMap<String, Object>> signup(UserDto userDto) {
        HashMap<String, Object> response = new HashMap<>();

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

        ResponseCookie cookie = ResponseCookie.from("token", token)
                .httpOnly(true)
                .secure(true)
                .path("/")
                .sameSite("None")
                .maxAge(7 * 24 * 60 * 60)
                .build();

        response.put("status", "success");
        response.put("message", "User created successfully");
        response.put("name", user.getName());
        response.put("emailId", user.getEmailId());

        return ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(response);
    }

    // ========================
    // LOGIN
    // ========================
    public ResponseEntity<HashMap<String, Object>> login(UserDto userDto) {
        HashMap<String, Object> response = new HashMap<>();

        Optional<User> userOpt = userRepository.findByEmailId(userDto.getEmailId());
        if (userOpt.isEmpty()) {
            response.put("status", "failed");
            response.put("message", "User not found");
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
        }

        User user = userOpt.get();
        if (!BcryptUtil.verify(userDto.getPassword(), user.getPassword())) {
            response.put("status", "failed");
            response.put("message", "Incorrect password");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
        }

        String token = jwtTokenUtil.getToken(user);

        ResponseCookie cookie = ResponseCookie.from("token", token)
                .httpOnly(true)
                .secure(true)
                .path("/")
                .sameSite("None")
                .maxAge(7 * 24 * 60 * 60)
                .build();

        response.put("status", "success");
        response.put("message", "Login successful");
        response.put("name", user.getName());
        response.put("emailId", user.getEmailId());

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(response);
    }

    public ResponseEntity<HashMap<String, Object>> logout() {
        HashMap<String, Object> response = new HashMap<>();

        ResponseCookie cookie = ResponseCookie.from("token", "")
                .httpOnly(true)
                .secure(false) // true in prod (HTTPS)
                .path("/")
                .sameSite("Lax")
                .maxAge(0)
                .build();

        response.put("status", "success");
        response.put("message", "Logged out successfully");

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(response);
    }


    // ========================
    // GET USER
    // ========================
    public ResponseEntity<HashMap<String, Object>> getUser(String token) {
        HashMap<String, Object> response = new HashMap<>();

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
            response.put("message", "Invalid or expired token");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
        }
    }

    // ========================
    // UPDATE USER (MVC)
    // ========================
    public ResponseEntity<?> updateUser(String token,
                                        MultipartFile channelPicture,
                                        String name) {

        HashMap<String, Object> response = new HashMap<>();

        try {
            User user = jwtTokenUtil.getUser(token);

            // ---- Update avatar ----
            if (channelPicture != null && !channelPicture.isEmpty()) {

                if (channelPicture.getContentType() == null ||
                        !channelPicture.getContentType().startsWith("image/")) {
                    return ResponseEntity.badRequest().body("Only image files are allowed");
                }

                String extension = "";
                String original = channelPicture.getOriginalFilename();
                if (original != null && original.contains(".")) {
                    extension = original.substring(original.lastIndexOf("."));
                }

                String s3Key = String.format(
                        "users/%d/channel/avatar_%d%s",
                        user.getUserId(),
                        System.currentTimeMillis(),
                        extension
                );

                s3Client.putObject(
                        PutObjectRequest.builder()
                                .bucket("newtube-videos")
                                .key(s3Key)
                                .contentType(channelPicture.getContentType())
                                .cacheControl("public, max-age=31536000")
                                .build(),
                        software.amazon.awssdk.core.sync.RequestBody.fromBytes(
                                channelPicture.getBytes()
                        )
                );

                user.setChannelPictureUrl(
                        "https://d3bf5hxirreilw.cloudfront.net/" + s3Key
                );
            }

            // ---- Update name ----
            if (name != null && !name.isBlank()) {
                user.setName(name.trim());
            }

            userRepository.save(user);

            response.put("status", "success");
            response.put("message", "User updated successfully");
            response.put("userId", user.getUserId());
            response.put("name", user.getName());
            response.put("emailId", user.getEmailId());
            response.put("channelPictureUrl", user.getChannelPictureUrl());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            e.printStackTrace();
            response.put("status", "failed");
            response.put("message", "Failed to update user");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    public ResponseEntity<HashMap<String, Object>> findUserById(Long userId) {
        HashMap<String, Object> response = new HashMap<>();

        try {
            User user = userRepository.findById(userId).orElseThrow(() -> new RuntimeException("User not found"));

            response.put("status", "success");
            response.put("userId", user.getUserId());
            response.put("name", user.getName());
            response.put("emailId", user.getEmailId());
            response.put("channelPictureUrl", user.getChannelPictureUrl());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            response.put("status", "failed");
            response.put("message", "Invalid or expired token");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
        }
    }
}
