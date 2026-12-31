package com.fitnationclub.api.service;

import com.fitnationclub.api.config.AppProperties;
import com.fitnationclub.api.exception.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.UUID;

@Service
public class FileStorageService {

    private final Path rootDir;

    public FileStorageService(AppProperties properties) {
        this.rootDir = Paths.get(properties.getStorage().getUploadDir()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(rootDir.resolve("faces"));
            Files.createDirectories(rootDir.resolve("checkins"));
        } catch (IOException ex) {
            throw new IllegalStateException("Could not initialize upload directories", ex);
        }
    }

    public StoredFile saveFacePhoto(String memberCode, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("EMPTY_FILE", "Photo file is required.");
        }
        String contentType = file.getContentType() != null ? file.getContentType() : "image/jpeg";
        String ext = extensionFor(contentType);
        String fileName = memberCode.toUpperCase() + "_" + UUID.randomUUID().toString().substring(0, 8) + ext;
        Path target = rootDir.resolve("faces").resolve(fileName);
        try {
            byte[] bytes = file.getBytes();
            Files.write(target, bytes);
            return new StoredFile("faces/" + fileName, contentType, bytes.length, bytes);
        } catch (IOException ex) {
            throw ApiException.badRequest("UPLOAD_FAILED", "Could not store face photo.");
        }
    }

    public StoredFile saveFacePhotoBase64(String memberCode, String base64) {
        byte[] bytes = decodeBase64(base64);
        String fileName = memberCode.toUpperCase() + "_" + UUID.randomUUID().toString().substring(0, 8) + ".jpg";
        Path target = rootDir.resolve("faces").resolve(fileName);
        try {
            Files.write(target, bytes);
            return new StoredFile("faces/" + fileName, "image/jpeg", bytes.length, bytes);
        } catch (IOException ex) {
            throw ApiException.badRequest("UPLOAD_FAILED", "Could not store base64 face photo.");
        }
    }

    public StoredFile saveCheckInSelfie(String memberCode, byte[] bytes, String contentType) {
        String safeType = contentType != null ? contentType : "image/jpeg";
        String ext = extensionFor(safeType);
        String fileName = memberCode.toUpperCase() + "_" + System.currentTimeMillis() + ext;
        Path target = rootDir.resolve("checkins").resolve(fileName);
        try {
            Files.write(target, bytes);
            return new StoredFile("checkins/" + fileName, safeType, bytes.length, bytes);
        } catch (IOException ex) {
            throw ApiException.badRequest("UPLOAD_FAILED", "Could not store check-in selfie.");
        }
    }

    public byte[] readFile(String relativePath) {
        try {
            Path resolved = rootDir.resolve(relativePath).normalize();
            if (!resolved.startsWith(rootDir) || !Files.exists(resolved)) {
                return new byte[0];
            }
            return Files.readAllBytes(resolved);
        } catch (IOException ex) {
            return new byte[0];
        }
    }

    public void deleteQuietly(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) return;
        try {
            Path resolved = rootDir.resolve(relativePath).normalize();
            if (resolved.startsWith(rootDir)) {
                Files.deleteIfExists(resolved);
            }
        } catch (IOException ignored) {
        }
    }

    public byte[] decodeBase64(String raw) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.badRequest("EMPTY_IMAGE", "Selfie image data is required.");
        }
        String clean = raw.contains(",") ? raw.substring(raw.indexOf(',') + 1) : raw;
        try {
            return Base64.getDecoder().decode(clean.trim());
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("INVALID_IMAGE", "Invalid base64 image data.");
        }
    }

    private String extensionFor(String contentType) {
        if (contentType.contains("png")) return ".png";
        if (contentType.contains("webp")) return ".webp";
        return ".jpg";
    }

    public record StoredFile(String relativePath, String contentType, long size, byte[] bytes) {}
}
