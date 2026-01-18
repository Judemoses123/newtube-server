package com.uploadMicroservice.uploadMicroservice.repositories;


import com.uploadMicroservice.uploadMicroservice.entities.UploadSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UploadSessionRepository extends JpaRepository<UploadSession, Long> {
    Optional<UploadSession> findByUploadId(String uploadId);
}
