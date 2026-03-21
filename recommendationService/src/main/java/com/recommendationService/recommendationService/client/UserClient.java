package com.recommendationService.recommendationService.client;

import com.recommendationService.recommendationService.dto.UserDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;


@FeignClient(name = "USER-SERVICE")
public interface UserClient {

    @GetMapping("/me")
    UserDto getCurrentUser(@CookieValue(name = "token") String token);
}
