package com.example.pawnshop.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;

@Service
public class FileService {

    private static final Logger log =
            LoggerFactory.getLogger(FileService.class);

    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final int MAX_SIDE = 6000;
    private static final long MAX_PIXELS = 16_000_000;

    private final Path uploadDir =
            Path.of("uploads").toAbsolutePath().normalize();

    public String save(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "Размер фотографии не должен превышать 5 МБ");
        }

        BufferedImage image = readImage(file);
        Path savedFile = null;

        try {
            Files.createDirectories(uploadDir);

            String fileName = UUID.randomUUID() + ".png";
            savedFile = uploadDir.resolve(fileName);

            if (!ImageIO.write(image, "png", savedFile.toFile())) {
                throw new IOException("Не удалось записать PNG");
            }

            return "/uploads/" + fileName;

        } catch (IOException e) {
            if (savedFile != null) {
                try {
                    Files.deleteIfExists(savedFile);
                } catch (IOException cleanupError) {
                    log.warn(
                            "Не удалось удалить незавершённый файл",
                            cleanupError);
                }
            }

            log.error("Не удалось сохранить фотографию", e);

            throw new IllegalArgumentException(
                    "Не удалось сохранить фотографию. "
                            + "Попробуйте позже.");
        } finally {
            image.flush();
        }
    }

    private BufferedImage readImage(MultipartFile file) {
        try (
                InputStream input = file.getInputStream();
                MemoryCacheImageInputStream imageInput =
                        new MemoryCacheImageInputStream(input)
        ) {
            Iterator<ImageReader> readers =
                    ImageIO.getImageReaders(imageInput);

            if (!readers.hasNext()) {
                throw new IllegalArgumentException(
                        "Файл не является поддерживаемым изображением");
            }

            ImageReader reader = readers.next();

            try {
                reader.setInput(imageInput, true, true);

                String format = reader.getFormatName()
                        .toLowerCase(Locale.ROOT);

                if (!format.equals("jpeg") && !format.equals("png")) {
                    throw new IllegalArgumentException(
                            "Допустимы только фотографии JPEG и PNG");
                }

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);

                if (width <= 0 || height <= 0
                        || width > MAX_SIDE || height > MAX_SIDE
                        || (long) width * height > MAX_PIXELS) {
                    throw new IllegalArgumentException(
                            "Уменьшите фотографию: не более 6000 пикселей "
                                    + "по каждой стороне и 16 мегапикселей.");
                }

                BufferedImage image = reader.read(0);

                if (image == null) {
                    throw new IOException("Не удалось прочитать изображение");
                }

                return image;

            } finally {
                reader.dispose();
            }

        } catch (IOException e) {
            log.warn("Ошибка чтения фотографии", e);

            throw new IllegalArgumentException(
                    "Фотография повреждена или не поддерживается. "
                            + "Выберите другой файл.");
        }
    }

}