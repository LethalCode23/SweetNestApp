package com.dh.demo.service;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

public interface IFileStorageService {

    String store(MultipartFile file, String subfolder);

    void delete(String fileUrl);

    /**
     * Borra los archivos recien cuando la transaccion actual hace commit: si el borrado
     * en BD falla (rollback), los archivos siguen en disco y la imagen no queda rota.
     * Sin transaccion activa, borra en el momento.
     */
    default void deleteAfterCommit(Collection<String> fileUrls) {

        List<String> urls = fileUrls.stream().filter(Objects::nonNull).toList();
        if (urls.isEmpty()) {
            return;
        }

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    urls.forEach(IFileStorageService.this::delete);
                }
            });
        } else {
            urls.forEach(this::delete);
        }
    }
}
