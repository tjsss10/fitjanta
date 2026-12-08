package com.fitjanta.model;

import jakarta.persistence.*;

/**
 * One 1 MB piece of a large media file (a video). Pieces are stored in order
 * (part 0, 1, 2 ...) and joined again when the video is played.
 */
@Entity
@Table(name = "media_chunks",
        uniqueConstraints = @UniqueConstraint(columnNames = {"file_name", "part"}),
        indexes = @Index(name = "idx_chunk_file", columnList = "file_name"))
public class MediaChunk {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "file_name", length = 64, nullable = false)
    private String fileName;

    @Column(name = "part", nullable = false)
    private int part;

    @Lob
    @Column(columnDefinition = "LONGBLOB")
    private byte[] data;

    public MediaChunk() {
    }

    public MediaChunk(String fileName, int part, byte[] data) {
        this.fileName = fileName;
        this.part = part;
        this.data = data;
    }

    public Long getId() { return id; }
    public String getFileName() { return fileName; }
    public int getPart() { return part; }
    public byte[] getData() { return data; }
}
