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
// import org.springframework.transaction.annotation.Transactional; // 제거됨

import ws.schild.jave.process.ffmpeg.DefaultFFMPEGLocator;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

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
            String ffmpegPath = new DefaultFFMPEGLocator().getExecutablePath();

            List<String> command = new ArrayList<>();
            command.add(ffmpegPath);

            final int duration = 3;
            final int transitionDuration = 1;

            // Input 설정
            for (String path : imageFilePaths) {
                command.add("-loop");
                command.add("1");
                command.add("-t");
                command.add(String.valueOf(duration));
                command.add("-i");
                command.add(path);
            }

            StringBuilder filterComplex = new StringBuilder();

            // Scale and pad
            for (int i = 0; i < imageFilePaths.size(); i++) {
                // setsar=1 추가하여 픽셀 비율 고정
                filterComplex.append("[").append(i).append(":v]scale=1920:1080:force_original_aspect_ratio=decrease,pad=1920:1080:(ow-iw)/2:(oh-ih)/2,setsar=1[v").append(i).append("];");
            }

            // Chain transitions (로직 수정됨)
            String lastStream = "v0";
            // 첫 번째 영상의 유효 길이는 duration과 같음
            double currentOffset = duration - transitionDuration;

            if (imageFilePaths.size() > 1) {
                for (int i = 0; i < imageFilePaths.size() - 1; i++) {
                    String outStream = "out" + i;

                    // offset은 이전 스트림이 끝나는 시점에서 transitionDuration을 뺀 값이어야 함
                    filterComplex.append("[").append(lastStream).append("][v").append(i + 1)
                            .append("]xfade=transition=fade:duration=").append(transitionDuration)
                            .append(":offset=").append(currentOffset)
                            .append("[").append(outStream).append("];");

                    lastStream = outStream;
                    // 다음 오프셋 계산: (영상 길이 - 겹치는 시간) 만큼 더해짐
                    currentOffset += (duration - transitionDuration);
                }
            }

            // 마지막 세미콜론 제거 로직
            if (filterComplex.length() > 0 && filterComplex.charAt(filterComplex.length() - 1) == ';') {
                filterComplex.setLength(filterComplex.length() - 1);
            }

            command.add("-filter_complex");
            command.add(filterComplex.toString());
            command.add("-map");
            command.add("[" + lastStream + "]");
            command.add("-c:v");
            command.add("libx264");
            command.add("-pix_fmt");
            command.add("yuv420p");
            command.add("-r");
            command.add("25");
            command.add("-y");
            command.add(outputFile.getAbsolutePath());

            log.info("FFmpeg command: {}", String.join(" ", command));
            ProcessBuilder pb = new ProcessBuilder(command);

            pb.redirectErrorStream(true);
            Process process = pb.start();

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    // 로그 레벨을 Error에서 Debug로 변경 (FFmpeg 출력은 에러가 아님)
                    log.debug("[FFmpeg] {}", line);
                }
            }

            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new RuntimeException("FFmpeg exited with code " + exitCode);
            }

            // Upload result
            // Entity 재조회 (GroupId가 필요하므로)
            SlideshowEntity entity = slideshowRepository.findById(slideshowId).orElseThrow();
            String key = "groups/" + entity.getGroupId() + "/slideshows/" + slideshowId + ".mp4";
            storageService.upload(key, Files.readAllBytes(outputFile.toPath()));

            // 3. 상태 업데이트 (COMPLETED)
            entity.setStatus("COMPLETED");
            entity.setResultUrl(key);
            entity.setResultThumbUrl(slideshowThumbUrl); // Set the slideshow thumbnail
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
