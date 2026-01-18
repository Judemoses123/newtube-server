package com.uploadMicroservice.uploadMicroservice.utils;

import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ObjectCannedACL;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.nio.file.Path;
import java.nio.file.Paths;

public class AWSCloudUtil {

    public static void uploadFileToS3(String bucketName, String keyName, String filePath) {
        // Create an S3 client that picks up credentials from ~/.aws/credentials
        S3Client s3 = S3Client.builder()
                .region(Region.AP_SOUTH_1) // Change if needed
                .credentialsProvider(ProfileCredentialsProvider.create())
                .build();

        try {
            PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                    .bucket(bucketName)
                    .key(keyName)
                    .acl(ObjectCannedACL.PUBLIC_READ)
                    .build();

            Path path = Paths.get(filePath);
            s3.putObject(putObjectRequest, RequestBody.fromFile(path));
            System.out.println("✅ Uploaded to S3: " + bucketName + "/" + keyName);
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            s3.close();
        }
    }
}
