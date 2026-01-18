package com.userMicroservice.userMicroservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

// Create a DTO class first
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class UpdateProfileRequest {
    private MultipartFile channelPicture;
    private String name;

    // Getters and setters
    public MultipartFile getChannelPicture() {
        return channelPicture;
    }

    public void setChannelPicture(MultipartFile channelPicture) {
        this.channelPicture = channelPicture;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}