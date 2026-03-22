package com.uploadMicroservice.uploadMicroservice.services;

import com.uploadMicroservice.uploadMicroservice.clients.UserClient;
import com.uploadMicroservice.uploadMicroservice.clients.VideoClient;
import com.uploadMicroservice.uploadMicroservice.dto.CompleteUploadRequest;
import com.uploadMicroservice.uploadMicroservice.dto.UploadSessionDto;
import com.uploadMicroservice.uploadMicroservice.dto.UserDto;
import com.uploadMicroservice.uploadMicroservice.dto.VideoDto;
import com.uploadMicroservice.uploadMicroservice.entities.UploadSession;
import com.uploadMicroservice.uploadMicroservice.repositories.UploadSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedUploadPartRequest;

import java.net.URL;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class UploadServiceTest {

    @Mock
    private UploadSessionRepository uploadSessionRepository;

    @Mock
    private UserClient userClient;

    @Mock
    private VideoClient videoClient;

    @Mock
    private S3Client s3Client;

    @Mock
    private S3Presigner s3Presigner;

    @InjectMocks
    private UploadService uploadService;

    private UserDto mockUser;
    private VideoDto mockVideo;

    @BeforeEach
    void setUp() {
        mockUser = new UserDto();
        mockUser.setUserId(1L);
        mockUser.setName("Test User");

        mockVideo = new VideoDto();
        mockVideo.setId(100L);
    }

    @Test
    void testCreateUploadSession_Success() throws Exception {
        UploadSessionDto requestDto = new UploadSessionDto();
        requestDto.setFileSize(25 * 1024 * 1024L); // 25 MB

        when(userClient.getCurrentUser("mock-token")).thenReturn(mockUser);
        when(videoClient.initiateVideo(any())).thenReturn(mockVideo);

        CreateMultipartUploadResponse createResponse = CreateMultipartUploadResponse.builder().uploadId("mock-upload-id").build();
        when(s3Client.createMultipartUpload(any(CreateMultipartUploadRequest.class))).thenReturn(createResponse);

        PresignedUploadPartRequest mockPresigned = mock(PresignedUploadPartRequest.class);
        when(mockPresigned.url()).thenReturn(new URL("https://mock-s3-url.com"));
        when(s3Presigner.presignUploadPart(any(java.util.function.Consumer.class))).thenReturn(mockPresigned);

        ResponseEntity<?> response = uploadService.createUploadSession(requestDto, "mock-token");

        assertEquals(200, response.getStatusCodeValue());
        Map<String, Object> body = (Map<String, Object>) response.getBody();
        assertNotNull(body);

        assertEquals("mock-upload-id", body.get("uploadId"));
        assertEquals(100L, body.get("videoId"));
        
        // 25MB should be 3 parts (10MB + 10MB + 5MB)
        List<String> urls = (List<String>) body.get("uploadUrls");
        assertEquals(3, urls.size());

        verify(uploadSessionRepository, times(1)).save(any(UploadSession.class));
    }

    @Test
    void testCompleteUpload_Success() {
        CompleteUploadRequest.PartETag part = new CompleteUploadRequest.PartETag();
        part.setPartNumber(1);
        part.setEtag("mock-etag");

        CompleteUploadRequest req = new CompleteUploadRequest();
        req.setUploadId("mock-upload-id");
        req.setKey("videos/100/raw/input.mp4");
        req.setParts(List.of(part));

        CompleteMultipartUploadResponse completeResponse = CompleteMultipartUploadResponse.builder()
                .key("videos/100/raw/input.mp4")
                .build();
        when(s3Client.completeMultipartUpload(any(CompleteMultipartUploadRequest.class))).thenReturn(completeResponse);

        UploadSession mockSession = new UploadSession();
        mockSession.setVideoId(100L);
        mockSession.setUserId(1L);
        when(uploadSessionRepository.findByUploadId("mock-upload-id")).thenReturn(Optional.of(mockSession));
        when(userClient.getCurrentUser("mock-token")).thenReturn(mockUser);

        when(videoClient.completeVideo(eq(100L), anyString())).thenReturn(mockVideo);

        VideoDto result = uploadService.completeUpload(req, "mock-token");

        assertEquals(100L, result.getId());
        assertEquals("COMPLETED", mockSession.getStatus());
        verify(uploadSessionRepository, times(1)).save(mockSession);
    }
}
