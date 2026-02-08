package com.babynme.app.api.slideshow.service;

import com.babynme.app.api.slideshow.event.SlideshowStatusChangedEvent;
import com.babynme.app.api.media.service.MediaService;
import com.babynme.app.domain.media.entity.MediaItemEntity;
import com.babynme.app.domain.media.repository.MediaItemRepository;
import com.babynme.app.domain.slideshow.entity.SlideshowEntity;
import com.babynme.app.domain.slideshow.entity.SlideshowItemEntity;
import com.babynme.app.domain.slideshow.repository.SlideshowItemRepository;
import com.babynme.app.domain.slideshow.repository.SlideshowRepository;
import com.babynme.app.infra.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import ws.schild.jave.process.ffmpeg.DefaultFFMPEGLocator;

import org.springframework.core.io.ClassPathResource;
import org.springframework.util.StreamUtils;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class AsyncSlideshowProcessor {

    private static final Logger log = LoggerFactory.getLogger(AsyncSlideshowProcessor.class);
    private final SlideshowRepository slideshowRepository;
    private final SlideshowItemRepository slideshowItemRepository;
    private final MediaItemRepository mediaItemRepository;
    private final StorageService storageService;
    private final ApplicationEventPublisher eventPublisher;
    private final MediaService mediaService;

    public AsyncSlideshowProcessor(SlideshowRepository slideshowRepository,
                                   SlideshowItemRepository slideshowItemRepository,
                                   MediaItemRepository mediaItemRepository,
                                   StorageService storageService,
                                   ApplicationEventPublisher eventPublisher,
                                   MediaService mediaService) {
        this.slideshowRepository = slideshowRepository;
        this.slideshowItemRepository = slideshowItemRepository;
        this.mediaItemRepository = mediaItemRepository;
        this.storageService = storageService;
        this.eventPublisher = eventPublisher;
        this.mediaService = mediaService;
    }

    @Async
    // @Transactional 제거: 긴 작업 동안 DB 커넥션을 잡지 않도록 함
    public void processSlideshow(UUID slideshowId) {
        Path tempDir = null;
        String slideshowThumbUrl = null;
        try {
            // 1. 상태 업데이트 (PROCESSING)
            updateStatus(slideshowId, "PROCESSING", null);

            List<SlideshowItemEntity> items = slideshowItemRepository.findBySlideshowIdOrderBySeqAsc(slideshowId);
            if (items.isEmpty()) {
                log.warn("No items found for slideshow {}", slideshowId);
                updateStatus(slideshowId, "FAILED", null);
                publishStatus(slideshowId, "FAILED");
                return;
            }

            // Regenerate thumbnail for the first item if needed
            if (!items.isEmpty()) {
                SlideshowItemEntity firstItem = items.get(0);
                Optional<MediaItemEntity> mediaItemOpt = mediaItemRepository.findById(firstItem.getMediaId());
                if (mediaItemOpt.isPresent()) {
                    try {
                        slideshowThumbUrl = mediaService.regenerateThumbnailForItem(mediaItemOpt.get());
                    } catch (Exception e) {
                        log.error("Failed to regenerate thumbnail for the first media item {} during slideshow processing", mediaItemOpt.get().getMediaId(), e);
                    }
                }
            }

            tempDir = Files.createTempDirectory("slideshow_" + slideshowId);
            List<String> imageFilePaths = new ArrayList<>();

            // 0. 리소스 파일 준비 (Intro & BGM)
            File introFile = new File(tempDir.toFile(), "intro.mp4");
            try (InputStream is = new ClassPathResource("assets/slideshow_intro.mp4").getInputStream();
                 FileOutputStream fos = new FileOutputStream(introFile)) {
                StreamUtils.copy(is, fos);
            }

            File bgmFile = new File(tempDir.toFile(), "bgm.mp3");
            try (InputStream is = new ClassPathResource("assets/slideshow_bgm.mp3").getInputStream();
                 FileOutputStream fos = new FileOutputStream(bgmFile)) {
                StreamUtils.copy(is, fos);
            }

            // 2. 이미지 다운로드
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
                updateStatus(slideshowId, "FAILED", null);
                publishStatus(slideshowId, "FAILED");
                return;
            }

            File outputFile = new File(tempDir.toFile(), "output.mp4");
            String ffmpegPath = new MyFFMPEGLocator().getExecutablePath();
            // Probe intro video dimensions
            int[] dim = getMediaDimensions(ffmpegPath, introFile);
            int width = dim[0];
            int height = dim[1];
            log.info("Probed intro video dimensions: {}x{}", width, height);
            // Probe intro video duration
            double introDuration = getMediaDuration(ffmpegPath, introFile);
            log.info("Probed intro video duration: {}s", introDuration);
            // --- Pre-process Images (Normalize Size & Orientation) ---
            List<String> normalizedImagePaths = new ArrayList<>();
            for (int i = 0; i < imageFilePaths.size(); i++) {
                File rawFile = new File(imageFilePaths.get(i));
                File normFile = new File(tempDir.toFile(), "norm_" + i + ".jpg");
                try {
                    normalizeImage(ffmpegPath, rawFile, normFile, width, height);
                    normalizedImagePaths.add(normFile.getAbsolutePath());
                } catch (Exception e) {
                    log.error("Failed to normalize image {}", rawFile.getName(), e);
                }
            }
            if (normalizedImagePaths.isEmpty()) {
                throw new RuntimeException("No images successfully processed");
            }
            List<String> command = new ArrayList<>();
            command.add(ffmpegPath);
            final int duration = 3;
            final int transitionDuration = 1;
            // Input 0: Intro Video
            command.add("-i");
            command.add(introFile.getAbsolutePath());
            // Input 1: BGM (looped)
            command.add("-stream_loop");
            command.add("-1");
            command.add("-i");
            command.add(bgmFile.getAbsolutePath());
            // Input 2+: Normalized Images
            for (String path : normalizedImagePaths) {
                command.add("-loop");
                command.add("1");
                command.add("-noautorotate");
                command.add("-t");
                command.add(String.valueOf(duration));
                command.add("-i");
                command.add(path);
            }
            StringBuilder filterComplex = new StringBuilder();
            // Prepare Intro [v_intro]
            filterComplex.append("[0:v]scale=").append(width).append(":").append(height)
                    .append(":force_original_aspect_ratio=decrease,pad=").append(width).append(":").append(height)
                    .append(":(ow-iw)/2:(oh-ih)/2,setsar=1,fps=25,format=yuv420p[v_intro];");
            // Process Images (already normalized)
            for (int i = 0; i < normalizedImagePaths.size(); i++) {
                int inputIndex = i + 2;
                filterComplex.append("[").append(inputIndex).append(":v]fps=25,format=yuv420p[v_img").append(i).append("];");
            }
            // Chain transitions
            String lastStream = "v_intro";
            double currentOffset = introDuration - transitionDuration;
            for (int i = 0; i < normalizedImagePaths.size(); i++) {
                String outStream = "v_mix" + i;
                filterComplex.append("[").append(lastStream).append("][v_img").append(i)
                        .append("]xfade=transition=fade:duration=").append(transitionDuration)
                        .append(":offset=").append(currentOffset)
                        .append("[").append(outStream).append("];");
                lastStream = outStream;
                currentOffset += (duration - transitionDuration);
            }
            filterComplex.append("[").append(lastStream).append("]null[v_out]");
            command.add("-filter_complex");
            command.add(filterComplex.toString());
            // Map Video and Audio
            command.add("-map");
            command.add("[v_out]");
            command.add("-map");
            command.add("1:a");
            command.add("-c:v");
            command.add("libx264");
            command.add("-threads");
            command.add("0");
            command.add("-pix_fmt");
            command.add("yuv420p");
            command.add("-r");
            command.add("25");
            command.add("-shortest");
            command.add("-y");
            command.add(outputFile.getAbsolutePath());
            log.info("FFmpeg command: {}", String.join(" ", command));
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);
            Process process = pb.start();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.contains("speed=")) {
                        log.info("[FFmpeg Progress] {}", line);
                    } else {
                        log.debug("[FFmpeg] {}", line);
                    }
                }
            }
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new RuntimeException("FFmpeg exited with code " + exitCode);
            }
            // Upload result
            SlideshowEntity entity = slideshowRepository.findById(slideshowId).orElseThrow();
            String key = "groups/" + entity.getGroupId() + "/slideshows/" + slideshowId + ".mp4";
            storageService.upload(key, Files.readAllBytes(outputFile.toPath()));
            // 3. 상태 업데이트 (COMPLETED)
            entity.setStatus("COMPLETED");
            entity.setResultUrl(key);
            entity.setResultThumbUrl(slideshowThumbUrl);
            slideshowRepository.save(entity);
            log.info("Slideshow completed. groupId={}, slideshowId={}", entity.getGroupId(), entity.getSlideshowId());
            eventPublisher.publishEvent(new SlideshowStatusChangedEvent(
                    entity.getGroupId(),
                    entity.getSlideshowId(),
                    entity.getStatus()
            ));
        } catch (Exception e) {
            log.error("Slideshow processing failed", e);
            updateStatus(slideshowId, "FAILED", null);
            publishStatus(slideshowId, "FAILED");
        } finally {
            if (tempDir != null) {
                deleteDirectory(tempDir.toFile());
            }
        }
    }

    private void normalizeImage(String ffmpegPath, File inputFile, File outputFile, int width, int height) throws Exception {
        int orientation = getMediaOrientation(ffmpegPath, inputFile);
        List<String> command = new ArrayList<>();
        command.add(ffmpegPath);
        command.add("-i");
        command.add(inputFile.getAbsolutePath());
        StringBuilder vf = new StringBuilder();
        if (orientation == 3) {
            vf.append("hflip,vflip,");
        } else if (orientation == 6) {
            vf.append("transpose=1,");
        } else if (orientation == 8) {
            vf.append("transpose=2,");
        }
        vf.append("scale=").append(width).append(":").append(height)
          .append(":force_original_aspect_ratio=decrease,pad=").append(width).append(":").append(height)
          .append(":(ow-iw)/2:(oh-ih)/2,setsar=1");
        command.add("-vf");
        command.add(vf.toString());
        command.add("-q:v");
        command.add("2");
        command.add("-y");
        command.add(outputFile.getAbsolutePath());
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        Process process = pb.start();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            while (reader.readLine() != null) {}
        }
        int exitCode = process.waitFor();
        if (exitCode != 0) {
            throw new RuntimeException("Image normalization failed for " + inputFile.getName());
        }
    }

    private double getMediaDuration(String ffmpegPath, File file) {
        double duration = 0.0;
        try {
            ProcessBuilder pb = new ProcessBuilder(ffmpegPath, "-i", file.getAbsolutePath());
            pb.redirectErrorStream(true);
            Process process = pb.start();

            // Regex: Duration: 00:00:08.43, ...
            Pattern pattern = Pattern.compile("Duration:\\s+(\\d{2}):(\\d{2}):(\\d{2}\\.\\d+)");

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    Matcher matcher = pattern.matcher(line);
                    if (matcher.find()) {
                        int hours = Integer.parseInt(matcher.group(1));
                        int minutes = Integer.parseInt(matcher.group(2));
                        double seconds = Double.parseDouble(matcher.group(3));
                        duration = hours * 3600 + minutes * 60 + seconds;
                        break;
                    }
                }
            }
            process.waitFor();
        } catch (Exception e) {
            log.warn("Failed to probe media duration for {}, using default 0.0", file.getName());
        }
        return duration;
    }

    private int[] getMediaDimensions(String ffmpegPath, File file) {
        int width = 1920; // Default
        int height = 1080;
        try {
            ProcessBuilder pb = new ProcessBuilder(ffmpegPath, "-i", file.getAbsolutePath());
            pb.redirectErrorStream(true);
            Process process = pb.start();
            
            Pattern pattern = Pattern.compile("Video:.*?,\\s*(\\d{2,5})x(\\d{2,5})");
            
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    Matcher matcher = pattern.matcher(line);
                    if (matcher.find()) {
                        width = Integer.parseInt(matcher.group(1));
                        height = Integer.parseInt(matcher.group(2));
                        // Break after first match
                        break;
                    }
                }
            }
            process.waitFor();
        } catch (Exception e) {
            log.warn("Failed to probe media dimensions for {}, using default 1920x1080", file.getName());
        }
        return new int[]{width, height};
    }

    private int getMediaOrientation(String ffmpegPath, File file) {
        int orientation = 1; // Default Normal
        try {
            ProcessBuilder pb = new ProcessBuilder(ffmpegPath, "-i", file.getAbsolutePath());
            pb.redirectErrorStream(true);
            Process process = pb.start();
            
            // Regex to find "Orientation: 6" or similar in metadata
            Pattern pattern = Pattern.compile("Orientation\\s*:\\s*(\\d+)");
            
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    Matcher matcher = pattern.matcher(line);
                    if (matcher.find()) {
                        orientation = Integer.parseInt(matcher.group(1));
                        break;
                    }
                }
            }
            process.waitFor();
        } catch (Exception e) {
            log.warn("Failed to probe media orientation for {}, assuming 1", file.getName());
        }
        return orientation;
    }

    // 상태 변경을 위한 별도 헬퍼 메서드 (트랜잭션 분리 효과)
    private void updateStatus(UUID id, String status, String resultUrl) {
        try {
            slideshowRepository.findById(id).ifPresent(entity -> {
                entity.setStatus(status);
                if (resultUrl != null) entity.setResultUrl(resultUrl);
                slideshowRepository.save(entity);
            });
        } catch (Exception e) {
            log.error("Failed to update status for slideshow {}", id, e);
        }
    }

    private void publishStatus(UUID slideshowId, String status) {
        slideshowRepository.findById(slideshowId).ifPresent(entity -> {
                log.info("Publishing slideshow status. groupId={}, slideshowId={}, status={}",
                        entity.getGroupId(), entity.getSlideshowId(), status);
                eventPublisher.publishEvent(new SlideshowStatusChangedEvent(
                        entity.getGroupId(),
                        entity.getSlideshowId(),
                        status
                ));
        });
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
