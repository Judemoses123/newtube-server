package com.uploadMicroservice.uploadMicroservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CompleteUploadRequest {

    private String uploadId;
    private String key;
    private List<PartETag> parts;

    @Data
    public static class PartETag {
        @JsonProperty("PartNumber")
        private int partNumber;

        @JsonProperty("ETag")
        private String etag;
    }
}
