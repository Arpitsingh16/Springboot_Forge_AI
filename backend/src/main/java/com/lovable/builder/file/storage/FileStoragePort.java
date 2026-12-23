package com.lovable.builder.file.storage;

public interface FileStoragePort {
    void putTextFile(String storageKey, String content);

    String readTextFile(String storageKey);

    void deleteFile(String storageKey);
}
