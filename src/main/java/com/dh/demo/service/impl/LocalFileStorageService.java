package com.dh.demo.service.impl;

import com.dh.demo.exception.FileStorageException;
import com.dh.demo.service.IFileStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Slf4j
@Service
public class LocalFileStorageService implements IFileStorageService {

    @Value("${app.upload.dir:uploads}")
    private String uploadDir;

    @Override
    public String store(MultipartFile file, String subfolder) {
        try {

            String fileName = UUID.randomUUID() + "_" +
                    StringUtils.cleanPath(file.getOriginalFilename());

            Path uploadPath = Paths.get(uploadDir, subfolder);
            Files.createDirectories(uploadPath);

            Path filePath = uploadPath.resolve(fileName);
            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

            return "/" + subfolder + "/" + fileName;

        } catch (IOException e) {
            throw new FileStorageException("Failed to store file", e);
        }
    }

    /**
     * Borra el archivo fisico de una URL relativa ("/hotel-images/xxx.jpg").
     * Ignora URLs externas (http...) y cualquier ruta que salga de uploadDir.
     * No lanza: un archivo que no se pudo borrar no debe deshacer el borrado en BD,
     * pero queda en el log para limpiarlo a mano.
     */
    @Override
    public void delete(String fileUrl) {

        if (fileUrl == null || fileUrl.isBlank() || fileUrl.contains("://")) {
            return;
        }

        try {

            Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
            Path filePath = root.resolve(fileUrl.replaceFirst("^/+", "")).normalize();

            if (!filePath.startsWith(root)) {
                log.warn("Se ignoro el borrado de un archivo fuera de {}: {}", root, fileUrl);
                return;
            }

            if (!Files.deleteIfExists(filePath)) {
                log.warn("No se encontro el archivo a borrar: {}", filePath);
            }

        } catch (IOException | InvalidPathException e) {
            log.warn("No se pudo borrar el archivo {}: {}", fileUrl, e.getMessage());
        }
    }
}
