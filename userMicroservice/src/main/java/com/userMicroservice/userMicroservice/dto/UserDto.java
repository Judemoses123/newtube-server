package com.userMicroservice.userMicroservice.dto;

import lombok.*;


@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserDto {
    private Long userId;
    private String name;
    private String emailId;
    private String password;
    private String channelPictureUrl;

    public UserDto(Long userId, String name, String emailId) {
        this.setUserId(userId);
        this.setName(name);
        this.setEmailId(emailId);
    }
}
