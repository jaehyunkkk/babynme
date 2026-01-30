package com.babynme.app.api.slideshow.service;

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
import ws.schild.jave.process.ffmpeg.DefaultFFMPEGLocator;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class AsyncSlideshowProcessor {

    private static final Logger log = LoggerFactory.getLogger(AsyncSlideshowProcessor.class);
    private final SlideshowRepository slideshowRepository;
    private final SlideshowItemRepository slideshowItemRepository;
    private final MediaItemRepository mediaItemRepository;
    private final StorageService storageService;

    public AsyncSlideshowProcessor(SlideshowRepository slideshowRepository,
                                   SlideshowItemRepository slideshowItemRepository,
                                   MediaItemRepository mediaItemRepository,
                                   StorageService storageService) {
        this.slideshowRepository = slideshowRepository;
        this.slideshowItemRepository = slideshowItemRepository;
        this.mediaItemRepository = mediaItemRepository;
        this.storageService = storageService;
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
            List<String> imageFilePaths = new ArrayList<>();
            for (SlideshowItemEntity item : items) {
                MediaItemEntity media = mediaItemRepository.findById(item.getMediaId()).orElse(null);
                if (media != null && "PHOTO".equalsIgnoreCase(media.getMediaType())) {
                    byte[] data = storageService.download(media.getStorageUrl());
                    if (data != null) {
                        String ext = getExtension(media.getStorageUrl());
                        File imageFile = new File(tempDir.toFile(), "img_" + item.getSeq() + ext);
                        Files.write(imageFile.toPath(), data);
                        imageFilePaths.add(imageFile.getAbsolutePath());
                    }
                }
            }

            if (imageFilePaths.isEmpty()) {
                log.warn("No images could be downloaded for slideshow {}", slideshowId);
                entity.setStatus("FAILED");
                slideshowRepository.save(entity);
                return;
            }

            File outputFile = new File(tempDir.toFile(), "output.mp4");
            String ffmpegPath = new DefaultFFMPEGLocator().getExecutablePath();
            
            List<String> command = new ArrayList<>();
            command.add(ffmpegPath);

            final int duration = 3; // seconds per image
            final int transitionDuration = 1; // seconds for transition

            // Add all images as inputs with loop and duration
            for (String path : imageFilePaths) {
                command.add("-loop");
                command.add("1");
                command.add("-t");
                command.add(String.valueOf(duration));
                command.add("-i");
                command.add(path);
            }

            StringBuilder filterComplex = new StringBuilder();
            
            // Scale and pad all inputs
            for (int i = 0; i < imageFilePaths.size(); i++) {
                filterComplex.append("[").append(i).append(":v]scale=1920:1080:force_original_aspect_ratio=decrease,pad=1920:1080:-1:-1,setsar=1,format=yuv420p[v").append(i).append("];");
            }

            // Chain transitions
            String currentStream = "[v0]";
            if (imageFilePaths.size() > 1) {
                for (int i = 0; i < imageFilePaths.size() - 1; i++) {
                    int offset = (i + 1) * duration - transitionDuration;
                    String nextStream = "[v" + (i + 1) + "]";
                    String outStream = "[out" + i + "]";
                    filterComplex.append(currentStream).append(nextStream).append("xfade=transition=fade:duration=").append(transitionDuration).append(":offset=").append(offset).append(outStream);
                    if (i < imageFilePaths.size() - 2) {
                        filterComplex.append(";");
                    }
                    currentStream = outStream;
                }
            } else {
                 filterComplex.setLength(filterComplex.length() - 1);
            }
            
            command.add("-filter_complex");
            command.add(filterComplex.toString());
            command.add("-map");
            command.add(currentStream);
            command.add("-y");
            command.add(outputFile.getAbsolutePath());
            
            log.error("FFmpeg command: {}", String.join(" ", command));
            ProcessBuilder pb = new ProcessBuilder(command);
            
            pb.redirectErrorStream(true);
            Process process = pb.start();
            
            try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.error("[FFmpeg] {}", line);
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

        } catch (Exception e) {
            log.error("Slideshow processing failed", e);
            slideshowRepository.findById(slideshowId).ifPresent(entity -> {
                entity.setStatus("FAILED");
                slideshowRepository.save(entity);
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