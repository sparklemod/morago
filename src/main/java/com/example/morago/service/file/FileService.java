package com.example.morago.service.file;

import com.example.morago.model.entity.File;
import com.example.morago.model.entity.base.User;
import com.example.morago.model.enums.FileType;
import com.example.morago.repository.FileRepository;
import com.example.morago.repository.UserRepository;
import com.example.morago.service.file.storage.FileStorage;
import com.example.morago.util.exception.FileUploadException;
import com.example.morago.util.exception.HandledException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FileService {
    private final FileRepository fileRepository;
    private final FileStorage fileStorage;
    private final UserRepository userRepository;

    // Загрузка нового файла или обновление предущего
    public File uploadFile(MultipartFile uploadedFile, FileType type, Long existingFileId) {
        validateFile(uploadedFile);
        String filename = Optional.ofNullable(uploadedFile.getOriginalFilename()).orElse("unnamed"); //
        String key = generateKey(filename, type);

        File fileToSave = existingFileId != null ? getFileById(existingFileId) : new File();

        return saveFile(uploadedFile, key, fileToSave);
    }

    public File replaceUserAvatar(Long userId, MultipartFile file) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new HandledException("User not found with id: " + userId));

        Long existingId = Optional.ofNullable(user.getImageFile())
                .map(File::getId)
                .orElse(null);
        File updated = uploadFile(file, FileType.AVATAR, existingId);
        user.setImageFile(updated);
        userRepository.save(user);
        return updated;
    }

    public void deleteFile(Long id) {
        File file = getFileById(id);
        fileStorage.deleteFile(file.getPath());
        fileRepository.delete(file);
    }

    @Transactional
    public void deleteUserAvatar(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new HandledException("User not found with id: " + userId));

        File avatar = user.getImageFile();
        if (avatar == null) {
            return;
        }

        user.setImageFile(null);
        userRepository.save(user);
        fileRepository.delete(avatar);
        fileStorage.deleteFile(avatar.getPath());
    }

    public File getFileById(Long id) {
        return fileRepository.findById(id)
                .orElseThrow(() -> new HandledException("File not found with id " + id));
    }

    public Page<File> getAllFiles(Pageable pageable) {
        return fileRepository.findAll(pageable);
    }

    // Сохранение файла
    private File saveFile(MultipartFile file, String key, File fileEntity) {
        if (fileEntity.getPath() != null) {
            fileStorage.deleteFile(fileEntity.getPath());
        }
        String savedKey = fileStorage.saveFile(file, key);
        fileEntity.setOriginalTitle(Optional.ofNullable(file.getOriginalFilename()).orElse("unnamed"));
        fileEntity.setPath(savedKey);
        fileEntity.setSize(file.getSize());
        fileEntity.setType(file.getContentType());
        return fileRepository.save(fileEntity);
    }

    // Валидация
    private void validateFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new FileUploadException("File cannot be empty");
        }
    }

    private String generateKey(String originalFilename, FileType type) {
        String prefix = switch (type) {
            case AVATAR -> "avatars/";
            case ICON -> "icons/";
        };
        return prefix + UUID.randomUUID() + "-" + originalFilename;
    }
}
