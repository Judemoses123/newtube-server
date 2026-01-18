package com.uploadMicroservice.uploadMicroservice.controllers;

import com.uploadMicroservice.uploadMicroservice.dto.CompleteUploadRequest;
import com.uploadMicroservice.uploadMicroservice.dto.UploadSessionDto;
import com.uploadMicroservice.uploadMicroservice.dto.VideoDto;
import com.uploadMicroservice.uploadMicroservice.services.UploadService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping(path = "")
public class UploadController {
    final UploadService uploadService;


    public UploadController(UploadService uploadService) {
        this.uploadService = uploadService;
    }

    @PostMapping("/initiate")
    public ResponseEntity<?> initiateUpload(
            @RequestBody UploadSessionDto uploadSessionDto,
            @CookieValue("token") String token
    ) {
        return uploadService.createUploadSession(uploadSessionDto, token);
    }


    @PutMapping("/initiate/{uploadId}/chunk")
    public ResponseEntity<?> uploadChunk() {
        return ResponseEntity.ok("HI 2");
    }

    @GetMapping("/initiate/{uploadId}/status")
    public ResponseEntity<?> getChunkStatus() {
        return ResponseEntity.ok("HI 3");
    }

    @PostMapping("/complete")
    public ResponseEntity<?> completeUpload(@RequestBody CompleteUploadRequest request) {
        try {
            System.out.println("📩 Complete upload request received!");
            System.out.println("uploadId = " + request.getUploadId());
            System.out.println("key = " + request.getKey());
            System.out.println("parts = " + request.getParts());

            VideoDto video = uploadService.completeUpload(request);

            if (video == null) {
                return ResponseEntity
                        .status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(Map.of("error", "Failed to finalize upload"));
            }

            return ResponseEntity.ok(video);

        } catch (IllegalArgumentException e) {
            // Client-side issue (bad data)
            return ResponseEntity
                    .badRequest()
                    .body(Map.of("error", e.getMessage()));

        } catch (Exception e) {
            // Server-side issue
            e.printStackTrace();
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "❌ Upload completion failed: " + e.getMessage()));
        }
    }


    @PostMapping
    public Map<String, Object> uploadVideo(
            @RequestParam("video") MultipartFile videoFile,
            @RequestParam("title") String title, @RequestParam("description") String description,
            @RequestParam("visibility") String visibility, @CookieValue(value = "token") String token) {
        try {

//            UserDto user = webClient.get().uri("http://localhost:8085/auth/getUser").cookie("token", token).retrieve()
//                    .bodyToMono(UserDto.class).block();
//            System.out.println(user);

//            int userId = user.getUserId();
//            if (user.getUserId() == 0) {
//                Map<String, Object> response = new HashMap<>();
//                response.put("status", "failed");
//                response.put("message", "Failed to upload video1");
//                return response;
//            }
//            Video video = new Video(userId, title, description, visibility);
//
//            Map<String, Object> response = webClient.post().uri("http://localhost:8084/video/upload")
//                    .body(BodyInserters.fromValue(video)).retrieve().bodyToMono(Map.class).block();
//
//            if (response.get("status").equals("success")) {
//                int videoId = (int) response.get("videoId");
//
//                // Use absolute path relative to your project
//                String basePath = "D:/java/newtube-server-master/uploads" + userId + "/video_" + videoId;
//                ;
//                File uploadsDir = new File(basePath);
//                if (!uploadsDir.exists()) {
//                    uploadsDir.mkdirs();
//                }
//
//                File videoUploadFile = new File(uploadsDir, "video_" + videoId + ".mp4");
//                videoFile.transferTo(videoUploadFile);
//
//                // Pass absolute path
//                String s3Url = VideoService.uploadVideoToS3(videoId, videoUploadFile, 1080);
//                System.out.println(s3Url);
//                // cleanup if you want
//                // videoUploadFile.delete();
//
//                return response;
//            } else {
//                response.put("status", "failed");
//                response.put("message", "Failed to upload video2");
//                System.out.println("Failed to save video to DB");
//                return response;
//            }
            Map<String, Object> response = new HashMap<>();
            response.put("status", "success");
            response.put("message", "Response Mocked");
            return response;
        } catch (Exception e) {
            System.out.println(e.getMessage());
            Map<String, Object> response = new HashMap<>();
            response.put("status", "failed");
            response.put("message", "Failed to upload video3");
            return response;
        }
    }
}
