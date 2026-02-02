package com.babynme.app.api.slideshow.service;

import com.babynme.app.api.slideshow.event.SlideshowStatusChangedEvent;
import com.babynme.app.domain.media.entity.MediaItemEntity;
import com.babynme.app.domain.media.repository.MediaItemRepository;
import com.babynme.app.domain.slideshow.entity.SlideshowEntity;
import com.babynme.app.domain.slideshow.entity.SlideshowItemEntity;
import com.babynme.app.domain.slideshow.repository.SlideshowItemRepository;
import com.babynme.app.domain.slideshow.repository.SlideshowRepository;
import com.babynme.app.infra.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.ApplicationEventPublisher;
import ws.schild.jave.process.ffmpeg.DefaultFFMPEGLocator;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

@Service
public class AsyncSlideshowProcessor {

    private static final Logger log = LoggerFactory.getLogger(AsyncSlideshowProcessor.class);
    private final SlideshowRepository slideshowRepository;
    private final SlideshowItemRepository slideshowItemRepository;
    private final MediaItemRepository mediaItemRepository;
    private final StorageService storageService;
    private final ApplicationEventPublisher eventPublisher;

    public AsyncSlideshowProcessor(SlideshowRepository slideshowRepository,
                                   SlideshowItemRepository slideshowItemRepository,
                                   MediaItemRepository mediaItemRepository,
                                   StorageService storageService,
                                   ApplicationEventPublisher eventPublisher) {
        this.slideshowRepository = slideshowRepository;
        this.slideshowItemRepository = slideshowItemRepository;
        this.mediaItemRepository = mediaItemRepository;
        this.storageService = storageService;
        this.eventPublisher = eventPublisher;
    }

    @Async
    @Transactional
    public void processSlideshow(UUID slideshowId) {
        Path tempDir = null;
        try {
            SlideshowEntity entity = slideshowRepository.findById(slideshowId).orElseThrow();
            entity.setStatus("PROCESSING");
            slideshowRepository.save(entity);

            List<SlideshowItemEntity> items = slideshowItemRepository.findBySlideshowIdOrderBySeqAsc(slideshowId);
            if (items.isEmpty()) {
                log.warn("No items found for slideshow {}", slideshowId);
                entity.setStatus("FAILED");
                slideshowRepository.save(entity);
                return;
            }

            tempDir = Files.createTempDirectory("slideshow_" + slideshowId);
            File listFile = new File(tempDir.toFile(), "input.txt");
            
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(listFile))) {
                for (SlideshowItemEntity item : items) {
                    MediaItemEntity media = mediaItemRepository.findById(item.getMediaId()).orElse(null);
                    if (media != null && "PHOTO".equalsIgnoreCase(media.getMediaType())) {
                        byte[] data = storageService.download(media.getStorageUrl());
                        if (data != null) {
                            String ext = getExtension(media.getStorageUrl());
                            File imageFile = new File(tempDir.toFile(), "img_" + item.getSeq() + ext);
                            Files.write(imageFile.toPath(), data);

                            writer.write("file '" + imageFile.getAbsolutePath().replace("\\", "/") + "'");
                            writer.newLine();
                            writer.write("duration 3");
                            writer.newLine();
                        }
                    }
                }
                // Repeat the last entry to ensure it's displayed for the full duration
                if (!items.isEmpty()) {
                    SlideshowItemEntity lastItem = items.get(items.size() - 1);
                    MediaItemEntity media = mediaItemRepository.findById(lastItem.getMediaId()).orElse(null);
                    if (media != null) {
                        String ext = getExtension(media.getStorageUrl());
                        File imageFile = new File(tempDir.toFile(), "img_" + lastItem.getSeq() + ext);
                        if (imageFile.exists()) {
                            writer.write("file '" + imageFile.getAbsolutePath().replace("\\", "/") + "'");
                            writer.newLine();
                        }
                    }
                }
            }

            File outputFile = new File(tempDir.toFile(), "output.mp4");
            
            // Get internal ffmpeg path from JAVE2
            String ffmpegPath = new DefaultFFMPEGLocator().getExecutablePath();

            ProcessBuilder pb = new ProcessBuilder(
                    ffmpegPath,
                    "-f", "concat",
                    "-safe", "0",
                    "-i", listFile.getAbsolutePath(),
                    "-vf", "scale=1920:1080:force_original_aspect_ratio=decrease,pad=1920:1080:(ow-iw)/2:(oh-ih)/2,format=yuv420p",
                    "-r", "25",
                    "-y",
                    outputFile.getAbsolutePath()
            );
            
            pb.redirectErrorStream(true);
            Process process = pb.start();
            
            // Read output to prevent blocking
            try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.debug("[FFmpeg] {}", line);
                }
            }
            
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new RuntimeException("FFmpeg exited with code " + exitCode);
            }

            // Upload result
            String key = "groups/" + entity.getGroupId() + "/slideshows/" + slideshowId + ".mp4";
            storageService.upload(key, Files.readAllBytes(outputFile.toPath()));

            entity.setStatus("COMPLETED");
            entity.setResultUrl(key);
            slideshowRepository.save(entity);
            eventPublisher.publishEvent(new SlideshowStatusChangedEvent(
                    entity.getGroupId(),
                    entity.getSlideshowId(),
                    entity.getStatus()
            ));

        } catch (Exception e) {
            log.error("Slideshow processing failed", e);
            slideshowRepository.findById(slideshowId).ifPresent(entity -> {
                entity.setStatus("FAILED");
                slideshowRepository.save(entity);
                eventPublisher.publishEvent(new SlideshowStatusChangedEvent(
                        entity.getGroupId(),
                        entity.getSlideshowId(),
                        entity.getStatus()
                ));
            });
        } finally {
            if (tempDir != null) {
                deleteDirectory(tempDir.toFile());
            }
        }
    }

    private String getExtension(String filename) {
        if (filename == null) return ".jpg";
        int i = filename.lastIndexOf('.');
        return i > 0 ? filename.substring(i) : ".jpg";
    }

    private void deleteDirectory(File file) {
        if (file.isDirectory()) {
            File[] entries = file.listFiles();
            if (entries != null) {
                for (File entry : entries) {
                    deleteDirectory(entry);
                }
            }
        }
        file.delete();
    }
}
