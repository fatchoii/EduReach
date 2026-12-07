package com.it342g02.vibecoder.edureach.controller;

import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Uploads a lesson file to Supabase Storage. Only instructors and admins reach this (see SecurityConfig).
 * The service key stays on the server; the browser only gets back the public file address.
 */
@RestController
@RequestMapping("/api/files")
public class FileUploadController {

    private static final Logger log = LoggerFactory.getLogger(FileUploadController.class);

    /**
     * Allowed extensions and the content type each is stored with. The type comes from this list,
     * never from the browser, so a file named ".pdf" can't be stored (and served) as a web page.
     */
    private static final Map<String, String> CONTENT_TYPES = Map.ofEntries(
            Map.entry("pdf", "application/pdf"),
            Map.entry("epub", "application/epub+zip"),
            Map.entry("doc", "application/msword"),
            Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
            Map.entry("txt", "text/plain; charset=utf-8"),
            Map.entry("mp4", "video/mp4"),
            Map.entry("webm", "video/webm"),
            Map.entry("mov", "video/quicktime"),
            Map.entry("mp3", "audio/mpeg"),
            Map.entry("wav", "audio/wav"),
            Map.entry("ogg", "audio/ogg"),
            Map.entry("m4a", "audio/mp4"),
            Map.entry("ppt", "application/vnd.ms-powerpoint"),
            Map.entry("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation")
    );

    private static final int MAX_NAME_LENGTH = 100;

    private final String supabaseUrl;
    private final String serviceKey;
    private final String bucket;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    public FileUploadController(
            @Value("${app.supabase.url:}") String supabaseUrl,
            @Value("${app.supabase.service-key:}") String serviceKey,
            @Value("${app.supabase.bucket:lesson-files}") String bucket) {
        this.supabaseUrl = supabaseUrl.replaceAll("/+$", "");
        this.serviceKey = serviceKey;
        this.bucket = bucket;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> upload(@RequestParam("file") MultipartFile file) {
        if (supabaseUrl.isBlank() || serviceKey.isBlank()) {
            return error(HttpStatus.SERVICE_UNAVAILABLE, "File uploads are not set up on the server yet.");
        }
        if (file == null || file.isEmpty()) {
            return error(HttpStatus.BAD_REQUEST, "Please choose a file to upload.");
        }

        String original = file.getOriginalFilename() != null ? file.getOriginalFilename() : "file";
        // Browsers on some systems send a full path; keep only the file name
        original = original.substring(Math.max(original.lastIndexOf('/'), original.lastIndexOf('\\')) + 1);
        int dot = original.lastIndexOf('.');
        String ext = dot >= 0 ? original.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
        String contentType = CONTENT_TYPES.get(ext);
        if (contentType == null) {
            return error(HttpStatus.BAD_REQUEST, "Unsupported file type" + (ext.isEmpty() ? "." : ": ." + ext));
        }

        String base = (dot > 0 ? original.substring(0, dot) : "file").replaceAll("[^a-zA-Z0-9._-]", "_");
        if (base.length() > MAX_NAME_LENGTH) {
            base = base.substring(0, MAX_NAME_LENGTH);
        }
        // The random prefix makes every stored name unique, so one upload can never replace another
        String objectPath = UUID.randomUUID() + "-" + base + "." + ext;
        String encodedPath = URLEncoder.encode(objectPath, StandardCharsets.UTF_8).replace("+", "%20");
        String uploadEndpoint = supabaseUrl + "/storage/v1/object/" + bucket + "/" + encodedPath;

        try {
            long size = file.getSize();
            // Stream from Spring's temporary file instead of loading the whole file into memory
            HttpRequest.BodyPublisher body = HttpRequest.BodyPublishers.fromPublisher(
                    HttpRequest.BodyPublishers.ofInputStream(() -> openStream(file)), size);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(uploadEndpoint))
                    .timeout(Duration.ofMinutes(5))
                    .header("Authorization", "Bearer " + serviceKey)
                    .header("apikey", serviceKey)
                    .header("Content-Type", contentType)
                    .header("x-upsert", "false")
                    .POST(body)
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                // Details go to the server log only; the browser gets a plain message
                log.warn("Supabase Storage upload failed: status {} body {}", response.statusCode(), response.body());
                return error(HttpStatus.BAD_GATEWAY, "The file could not be stored. Please try again.");
            }

            String publicUrl = supabaseUrl + "/storage/v1/object/public/" + bucket + "/" + encodedPath;
            return ResponseEntity.ok(Map.of("url", publicUrl, "fileName", original));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return error(HttpStatus.SERVICE_UNAVAILABLE, "The upload was interrupted. Please try again.");
        } catch (Exception ex) {
            log.warn("Upload error", ex);
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "The file could not be uploaded. Please try again.");
        }
    }

    private static InputStream openStream(MultipartFile file) {
        try {
            return file.getInputStream();
        } catch (java.io.IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("message", message));
    }
}
