package com.watchService.watchService.service;

import com.watchService.watchService.client.UserClient;
import com.watchService.watchService.client.VideoClient;
import com.watchService.watchService.dto.*;
import com.watchService.watchService.entity.Video;
import com.watchService.watchService.entity.WatchSession;
import com.watchService.watchService.repository.VideoRepository;
import com.watchService.watchService.repository.WatchSessionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class WatchService {

    private final VideoClient videoClient;
    private final WatchSessionRepository watchSessionRepository;
    private final VideoRepository videoRepository;
    private final UserClient userClient;

    public WatchService(VideoClient videoClient, WatchSessionRepository watchSessionRepository, VideoRepository videoRepository, UserClient userClient) {
        this.videoClient = videoClient;
        this.watchSessionRepository = watchSessionRepository;
        this.videoRepository = videoRepository;
        this.userClient = userClient;
    }

    public void recordView(Long videoId) {
        videoClient.incrementViewCount(videoId);
    }

    public WatchVideoResponseDto getVideoForWatch(Long videoId, String token) {

        WatchVideoResponseDto video = videoClient.getWatchData(videoId);

        String visibility = video.getVisibility();
        if (visibility.equals("PRIVATE")) {
            if (token == null) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "This video is private. Sign in to watch.");
            }
            UserDto user = userClient.getCurrentUser(token);
            if (!user.getUserId().equals(video.getUserId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not authorized to watch this video.");
            }
        }

        WatchVideoResponseDto response = new WatchVideoResponseDto();


        response.setVideoId(video.getVideoId());
        response.setTitle(video.getTitle());
        response.setDescription(video.getDescription());
        response.setHlsUrl(video.getHlsUrl());
        response.setChannelName(video.getChannelName());
        response.setChannelPictureUrl(video.getChannelPictureUrl());
        response.setViewCount(video.getViewCount());
        response.setUploadedAt(video.getUploadedAt());
        response.setAvailableResolutions(video.getAvailableResolutions());
        response.setDefaultQuality(video.getDefaultQuality());

        return response;
    }

    public WatchSessionDto resumeWatch(Long videoId, String token) {

        if (token == null || token.isBlank()) {
            WatchSessionDto guest = new WatchSessionDto();
            guest.setVideoId(videoId);
            guest.setLastWatchedSecond(0L);
            guest.setSessionId(null);
            return guest;
        }

        UserDto user = userClient.getCurrentUser(token);

        Optional<WatchSession> existingSession =
                watchSessionRepository
                        .findTopByUserIdAndVideoIdAndStatusOrderByLastUpdatedAtDesc(
                                user.getUserId(),
                                videoId,
                                WatchSession.Status.IN_PROGRESS
                        );

        WatchSession session;

        if (existingSession.isPresent()) {
            session = existingSession.get();
            session.setLastUpdatedAt(LocalDateTime.now());
        } else {
            WatchVideoResponseDto video = videoClient.getWatchData(videoId);
            String visibility = video.getVisibility();
            if (visibility.equals("PRIVATE")) {
                if (token == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "This video is private. Sign in to watch.");
                }
                if (!user.getUserId().equals(video.getUserId())) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not authorized to watch this video.");
                }
            }

            session = new WatchSession();
            session.setSessionId(UUID.randomUUID().toString());
            session.setUserId(user.getUserId());
            session.setVideoId(videoId);
            session.setLastWatchedSecond(0L);
            session.setVideoDuration(video.getVideoDuration());
            session.setStatus(WatchSession.Status.IN_PROGRESS);
            session.setStartedAt(LocalDateTime.now());
            session.setLastUpdatedAt(LocalDateTime.now());
        }

        watchSessionRepository.save(session);

        WatchSessionDto w = new WatchSessionDto();

        w.setSessionId(session.getSessionId());
        w.setVideoId(session.getVideoId());
        w.setLastWatchedSecond(session.getLastWatchedSecond());
        w.setStatus(session.getStatus());

        return w;
    }

    public void updateProgress(String sessionId, WatchProgressUpdateRequestDto request) {

        WatchSession session = watchSessionRepository
                .findBySessionId(sessionId)
                .orElseThrow(() -> new RuntimeException("Watch session not found"));

        if (session.getStatus() == WatchSession.Status.COMPLETED) return;

        Long incoming = request.getLastWatchedSecond();
        Long previous = session.getLastWatchedSecond();

        if (incoming == null || incoming <= previous) {
            return;
        }

        long delta = incoming - previous;

        if (delta > 10) {
            delta = 10;
        }

        session.setWatchedSeconds(session.getWatchedSeconds() + delta);

        session.setLastWatchedSecond(incoming);
        session.setLastUpdatedAt(LocalDateTime.now());

        evaluateAndCountView(session);

        watchSessionRepository.save(session);
    }


    public void completeWatch(String sessionId) {
        WatchSession session = watchSessionRepository
                .findBySessionId(sessionId)
                .orElseThrow(() -> new RuntimeException("Watch session not found"));

        if (session.getStatus() == WatchSession.Status.COMPLETED) return;

        // Safety check
        if (session.getVideoDuration() != null) {
            long watched = session.getLastWatchedSecond();
            Double duration = session.getVideoDuration();

            if (watched < duration * 0.9) {
                return; // reject premature completion
            }
        }

        session.setStatus(WatchSession.Status.COMPLETED);
        session.setEndedAt(LocalDateTime.now());

        watchSessionRepository.save(session);
    }

    private void countView(WatchSession session) {
        videoClient.incrementViewCount(session.getVideoId());

        session.setViewCounted(true);
        watchSessionRepository.save(session);
    }


    private void evaluateAndCountView(WatchSession session) {

        if (session.getViewCounted()) return;

        long watched = session.getWatchedSeconds();
        Double duration = session.getVideoDuration();

        if (duration == null) {
            if (watched >= 30) {
                countView(session);
            }
            return;
        }

        if (watched >= 30 || watched >= duration * 0.3) {
            countView(session);
        }
    }

    public List<WatchSessionDto> getHistory(String token) {
        UserDto user = userClient.getCurrentUser(token);

        List<WatchSession> sessions =
                watchSessionRepository
                        .findByUserIdAndLastWatchedSecondGreaterThanOrderByLastUpdatedAtDesc(
                                user.getUserId(),
                                5L
                        );

        Map<Long, WatchSession> latestPerVideo = new LinkedHashMap<>();
        for (WatchSession session : sessions) {
            latestPerVideo.putIfAbsent(session.getVideoId(), session);
        }

        if (latestPerVideo.isEmpty()) {
            return List.of();
        }

        List<Long> videoIds = new ArrayList<>(latestPerVideo.keySet());

        Map<Long, Video> videoMap =
                videoRepository.findByIdIn(videoIds)
                        .stream()
                        .collect(Collectors.toMap(Video::getId, v -> v));

        return latestPerVideo.values()
                .stream()
                .map(s -> {
                    Video v = videoMap.get(s.getVideoId());
                    if (v == null) return null;

                    return new WatchSessionDto(
                            s.getSessionId(),
                            s.getVideoId(),
                            s.getLastWatchedSecond(),
                            s.getStatus(),

                            // Video display fields
                            v.getThumbnailUrl(),
                            v.getViewCount(),
                            v.getVideoDuration(),
                            v.getUploadedAt(),
                            v.getUserId(),
                            v.getChannelName(),
                            v.getChannelPictureUrl(),
                            v.getTitle()
                    );
                })
                .filter(Objects::nonNull)
                .toList();
    }


    public List<ContinueWatchingVideoDto> getContinue(String token) {

        UserDto user = userClient.getCurrentUser(token);

        List<WatchSession> sessions =
                watchSessionRepository
                        .findByUserIdAndStatusAndLastWatchedSecondGreaterThanOrderByLastUpdatedAtDesc(
                                user.getUserId(),
                                WatchSession.Status.IN_PROGRESS,
                                10L
                        );

        if (sessions.isEmpty()) return List.of();

        List<Long> videoIds = sessions.stream()
                .map(WatchSession::getVideoId)
                .toList();

        Map<Long, Video> videoMap =
                videoRepository.findByIdIn(videoIds)
                        .stream()
                        .collect(Collectors.toMap(Video::getId, v -> v));

        return sessions.stream()
                .map(session -> {
                    Video v = videoMap.get(session.getVideoId());
                    if (v == null) return null;

                    ContinueWatchingVideoDto dto = new ContinueWatchingVideoDto();
                    dto.setVideoId(v.getId());
                    dto.setVideoTitle(v.getTitle());
                    dto.setThumbnailUrl(v.getThumbnailUrl());
                    dto.setViewCount(v.getViewCount());
                    dto.setUploadedAt(v.getUploadedAt());

                    dto.setLastWatchedSecond(session.getLastWatchedSecond());
                    dto.setVideoDuration(session.getVideoDuration());
                    dto.setUserId(v.getUserId());
                    dto.setChannelName(v.getChannelName());
                    dto.setChannelPictureUrl(
                            v.getChannelPictureUrl()
                    );

                    if (session.getVideoDuration() != null && session.getVideoDuration() > 0) {
                        dto.setProgressPercent(
                                (session.getLastWatchedSecond() * 100.0)
                                        / session.getVideoDuration()
                        );
                    } else {
                        dto.setProgressPercent(0);
                    }

                    return dto;
                })
                .filter(Objects::nonNull)
                .toList();
    }

}

