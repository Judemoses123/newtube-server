package com.watchService.watchService.client;

import com.watchService.watchService.dto.UserDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;


@FeignClient(name = "USER-SERVICE")
public interface UserClient {

    @GetMapping("/me")
    // Explicitly define the name of the cookie
    UserDto getCurrentUser(@CookieValue(name = "token") String token);
}
