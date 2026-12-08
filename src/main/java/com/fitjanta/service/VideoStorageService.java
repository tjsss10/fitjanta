package com.fitjanta.service;

import com.fitjanta.model.Media;
import com.fitjanta.model.MediaChunk;
import com.fitjanta.repository.MediaChunkRepository;
import com.fitjanta.repository.MediaRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

/**
 * Stores short video clips in MySQL, split into 1 MB pieces.
 * (TiDB Cloud refuses single rows bigger than ~6 MB, so one big blob would fail.)
 * Served with byte ranges by MediaController so phones can seek and stream.
 */
@Service
public class VideoStorageService {

    public static final long MAX_BYTES = 40L * 1024 * 1024;   // 40 MB, about a 60 s phone clip
    public static final int CHUNK = 1024 * 1024;

    private final MediaRepository media;
    private final MediaChunkRepository chunks;

    public VideoStorageService(MediaRepository media, MediaChunkRepository chunks) {
        this.media = media;
        this.chunks = chunks;
    }

    /** Saves the clip and returns its URL path, e.g. /uploads/videos/abc.mp4 */
    public String save(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Choose a video first.");
        if (file.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("Video is too large (max 40 MB). Trim it to under a minute.");
        }
        try (InputStream in = file.getInputStream()) {
            byte[] head = in.readNBytes(16);
            String ext = detectVideoType(head);
            if (ext == null) throw new IllegalArgumentException("Only MP4, MOV or WEBM videos are supported.");
            String fileName = UUID.randomUUID() + "." + ext;
            try {
                // Write the pieces first; the media row is saved last, so a failed upload never shows up
                int part = 0;
                long total = 0;
                byte[] carry = head;
                while (true) {
                    byte[] rest = in.readNBytes(CHUNK - carry.length);
                    byte[] piece = new byte[carry.length + rest.length];
                    System.arraycopy(carry, 0, piece, 0, carry.length);
                    System.arraycopy(rest, 0, piece, carry.length, rest.length);
                    carry = new byte[0];
                    if (piece.length == 0) break;
                    chunks.save(new MediaChunk(fileName, part++, piece));
                    total += piece.length;
                    if (piece.length < CHUNK) break;
                }
                Media m = new Media();
                m.setFileName(fileName);
                m.setFolder("videos");
                m.setContentType(contentTypeFor(ext));
                m.setData(null);
                m.setSizeBytes(total);
                m.setChunkCount(part);
                media.save(m);
                return "/uploads/videos/" + fileName;
            } catch (IOException | RuntimeException e) {
                try { chunks.deleteByFileName(fileName); } catch (Exception ignored) { /* best effort */ }
                throw e;
            }
        }
    }

    public void delete(String urlPath) {
        if (urlPath == null || !urlPath.matches("^/uploads/videos/[0-9a-f-]+\\.(mp4|mov|webm)$")) return;
        String fileName = urlPath.substring(urlPath.lastIndexOf('/') + 1);
        chunks.deleteByFileName(fileName);
        if (media.existsById(fileName)) media.deleteById(fileName);
    }

    static String contentTypeFor(String ext) {
        return switch (ext) {
            case "mov" -> "video/quicktime";
            case "webm" -> "video/webm";
            default -> "video/mp4";
        };
    }

    /** Checks the first bytes so only real video files are stored. */
    static String detectVideoType(byte[] h) {
        if (h.length < 12) return null;
        if (h[4] == 'f' && h[5] == 't' && h[6] == 'y' && h[7] == 'p') {
            String brand = new String(h, 8, 4, java.nio.charset.StandardCharsets.US_ASCII);
            return brand.startsWith("qt") ? "mov" : "mp4";
        }
        if ((h[0] & 0xFF) == 0x1A && (h[1] & 0xFF) == 0x45 && (h[2] & 0xFF) == 0xDF && (h[3] & 0xFF) == 0xA3) return "webm";
        return null;
    }
}
