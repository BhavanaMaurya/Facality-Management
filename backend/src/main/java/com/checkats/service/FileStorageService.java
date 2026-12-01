package com.checkats.service;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

/**
 * Stores uploaded files in the configured upload directory (app.storage.upload-dir).
 */
public interface FileStorageService {

    /** Accepts PDF, PNG and JPEG files. */
    StoredFile storeDocument(MultipartFile file);

    /** Accepts PDF, images, Word, Excel, PowerPoint, text and zip files. */
    StoredFile storeTaskFile(MultipartFile file);

    Resource load(String storedName);

    /** Removes the file if it exists; never fails. */
    void delete(String storedName);

    /** @param storedName file name inside the upload directory */
    record StoredFile(String storedName, String contentType) {
    }
}
