package com.checkats.service.impl;

import com.checkats.config.AppProperties;
import com.checkats.exception.ApiException;
import com.checkats.service.FileStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
public class FileStorageServiceImpl implements FileStorageService {

    /** Allowed extensions and their content types. */
    private static final Map<String, String> DOCUMENT_TYPES = Map.of(
            "pdf", "application/pdf",
            "png", "image/png",
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg");

    /** Task files: documents plus Office files, text and zip. Never HTML or SVG, which a browser could run. */
    private static final Map<String, String> TASK_FILE_TYPES = Map.ofEntries(
            Map.entry("pdf", "application/pdf"),
            Map.entry("png", "image/png"),
            Map.entry("jpg", "image/jpeg"),
            Map.entry("jpeg", "image/jpeg"),
            Map.entry("doc", "application/msword"),
            Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
            Map.entry("xls", "application/vnd.ms-excel"),
            Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
            Map.entry("ppt", "application/vnd.ms-powerpoint"),
            Map.entry("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
            Map.entry("txt", "text/plain"),
            Map.entry("zip", "application/zip"));

    private final Path root;

    public FileStorageServiceImpl(AppProperties properties) {
        this.root = Path.of(properties.storage().uploadDir()).toAbsolutePath().normalize();
    }

    @Override
    public StoredFile storeDocument(MultipartFile file) {
        return store(file, DOCUMENT_TYPES, "Attachment must be a PDF, PNG or JPG file");
    }

    @Override
    public StoredFile storeTaskFile(MultipartFile file) {
        return store(file, TASK_FILE_TYPES,
                "File must be a PDF, image, Word, Excel, PowerPoint, text or zip file");
    }

    private StoredFile store(MultipartFile file, Map<String, String> types, String typeError) {
        if (file.isEmpty()) {
            throw ApiException.badRequest("The attachment is empty");
        }
        String extension = StringUtils.getFilenameExtension(file.getOriginalFilename());
        extension = extension == null ? "" : extension.toLowerCase(Locale.ROOT);
        if (!types.containsKey(extension)) {
            throw ApiException.badRequest(typeError);
        }
        String storedName = UUID.randomUUID() + "." + extension;
        try (InputStream in = file.getInputStream()) {
            Files.createDirectories(root);
            Files.copy(in, root.resolve(storedName), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            log.error("Could not store upload {}", storedName, ex);
            throw new IllegalStateException("Could not store the attachment", ex);
        }
        return new StoredFile(storedName, types.get(extension));
    }

    @Override
    public Resource load(String storedName) {
        Path path = resolve(storedName);
        try {
            Resource resource = new UrlResource(path.toUri());
            if (!resource.exists()) {
                throw ApiException.notFound("Attachment not found");
            }
            return resource;
        } catch (MalformedURLException ex) {
            throw ApiException.notFound("Attachment not found");
        }
    }

    @Override
    public void delete(String storedName) {
        if (storedName == null) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(storedName));
        } catch (IOException | ApiException ex) {
            log.warn("Could not delete upload {}", storedName, ex);
        }
    }

    private Path resolve(String storedName) {
        Path path = root.resolve(storedName).normalize();
        if (!path.startsWith(root)) {
            throw ApiException.notFound("Attachment not found");
        }
        return path;
    }
}
