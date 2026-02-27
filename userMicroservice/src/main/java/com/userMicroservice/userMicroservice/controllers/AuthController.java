package com.userMicroservice.userMicroservice.controllers;

import com.userMicroservice.userMicroservice.dto.UserDto;
import com.userMicroservice.userMicroservice.service.AuthService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // ========================
    // SIGNUP
    // ========================
    @PostMapping("/signup")
    public ResponseEntity<?> signup(@RequestBody UserDto userDto) {
        return authService.signup(userDto);
    }

    // ========================
    // LOGIN
    // ========================
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody UserDto userDto) {
        return authService.login(userDto);
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout() {
        return authService.logout();
    }

    // ========================
    // GET CURRENT USER
    // ========================
    @GetMapping("/me")
    public ResponseEntity<?> getMe(@CookieValue("token") String token) {
        return authService.getUser(token);
    }

    // ========================
    // UPDATE CURRENT USER
    // ========================
    @PutMapping(
            value = "/me",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> updateMe(
            @CookieValue("token") String token,
            @RequestPart(value = "channelPicture", required = false) MultipartFile channelPicture,
            @RequestPart(value = "name", required = false) String name
    ) {
        return authService.updateUser(token, channelPicture, name);
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<?> getUser(@PathVariable Long userId) {
        return authService.findUserById(userId);
    }

}
