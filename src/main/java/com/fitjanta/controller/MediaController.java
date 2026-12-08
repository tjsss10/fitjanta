package com.fitjanta.controller;

import com.fitjanta.model.Media;
import com.fitjanta.repository.MediaChunkRepository;
import com.fitjanta.repository.MediaRepository;
import com.fitjanta.service.VideoStorageService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Serves photos and videos stored in MySQL at /uploads/{folder}/{fileName}.
 * Videos answer byte-range requests (206) so phones can stream and seek,
 * which Safari on iPhone requires before it plays a video at all.
 */
@RestController
public class MediaController {

    private static final Pattern RANGE = Pattern.compile("bytes=(\\d*)-(\\d*)");
    private static final int MAX_RANGE = 2 * VideoStorageService.CHUNK;   // send at most 2 MB per request

    private final MediaRepository mediaRepository;
    private final MediaChunkRepository chunkRepository;

    public MediaController(MediaRepository mediaRepository, MediaChunkRepository chunkRepository) {
        this.mediaRepository = mediaRepository;
        this.chunkRepository = chunkRepository;
    }

    @GetMapping("/uploads/{folder}/{fileName:.+}")
    public ResponseEntity<byte[]> file(@PathVariable String folder, @PathVariable String fileName,
                                       @RequestHeader(value = HttpHeaders.RANGE, required = false) String range) {
        Optional<Media> found = mediaRepository.findById(fileName).filter(m -> m.getFolder().equals(folder));
        if (found.isEmpty()) return ResponseEntity.notFound().build();
        Media m = found.get();
        CacheControl cache = CacheControl.maxAge(30, TimeUnit.DAYS).cachePublic();   // UUID names never change

        if (!m.isChunked()) {
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(m.getContentType()))
                    .cacheControl(cache)
                    .body(m.getData());
        }

        long size = m.getSizeBytes();
        long start = 0, end = Math.min(size, MAX_RANGE) - 1;
        boolean partial = false;
        if (range != null) {
            Matcher r = RANGE.matcher(range.trim());
            if (r.matches()) {
                partial = true;
                if (r.group(1).isEmpty()) {                 // "bytes=-500": the last 500 bytes
                    long n = Long.parseLong(r.group(2));
                    start = Math.max(0, size - n);
                    end = size - 1;
                } else {
                    start = Long.parseLong(r.group(1));
                    end = r.group(2).isEmpty() ? size - 1 : Long.parseLong(r.group(2));
                }
                if (start >= size || start > end) {
                    return ResponseEntity.status(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE)
                            .header(HttpHeaders.CONTENT_RANGE, "bytes */" + size).build();
                }
                end = Math.min(Math.min(end, size - 1), start + MAX_RANGE - 1);
            }
        }
        if (!partial && size <= MAX_RANGE) end = size - 1;

        byte[] body = read(fileName, start, end);
        ResponseEntity.BodyBuilder res = partial || end < size - 1
                ? ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
                        .header(HttpHeaders.CONTENT_RANGE, "bytes " + start + "-" + end + "/" + size)
                : ResponseEntity.ok();
        return res.contentType(MediaType.parseMediaType(m.getContentType()))
                .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                .cacheControl(cache)
                .body(body);
    }

    /** Joins the bytes start..end (inclusive) from the stored 1 MB pieces. */
    private byte[] read(String fileName, long start, long end) {
        int chunk = VideoStorageService.CHUNK;
        ByteArrayOutputStream out = new ByteArrayOutputStream((int) (end - start + 1));
        for (int part = (int) (start / chunk); part <= (int) (end / chunk); part++) {
            byte[] data = chunkRepository.findByFileNameAndPart(fileName, part).map(c -> c.getData()).orElse(new byte[0]);
            long partStart = (long) part * chunk;
            int from = (int) Math.max(0, start - partStart);
            int to = (int) Math.min(data.length, end - partStart + 1);
            if (to > from) out.write(data, from, to - from);
        }
        return out.toByteArray();
    }
}
