/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.sdk.adapter.s3;

import com.carvetrace.protocol.event.CarveEvent;
import com.carvetrace.sdk.adapter.EventSink;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * S3 {@link EventSink} for CarveTrace : uploads each event as an S3 object keyed by
 * {@code <prefix>/<hash-prefix>/<full-hash>}. Supports AWS S3, MinIO, and Azure Blob via the S3
 * API. Apache 2.0.
 *
 * <p>REPACKAGING.FULL Step 11. Use the awssdk v2 {@link S3Client} configuration externally and
 * inject it ; the sink does not own credentials. Idempotency : same {@code event.hash()} produces
 * the same key, S3 PutObject is naturally idempotent.
 */
public final class S3EventSink implements EventSink {

    private final S3Client s3;
    private final String bucket;
    private final String prefix;
    private final String sinkId;
    private final boolean deleteSupported;

    public S3EventSink(S3Client s3, String bucket, String prefix) {
        this(s3, bucket, prefix, false);
    }

    public S3EventSink(S3Client s3, String bucket, String prefix, boolean deleteSupported) {
        this.s3 = Objects.requireNonNull(s3, "s3");
        this.bucket = Objects.requireNonNull(bucket, "bucket");
        this.prefix = (prefix == null || prefix.isEmpty()) ? "" : (prefix.endsWith("/") ? prefix : prefix + "/");
        this.sinkId = "s3://" + bucket + "/" + this.prefix;
        this.deleteSupported = deleteSupported;
    }

    @Override public String sinkId() { return sinkId; }

    @Override
    public void write(CarveEvent event) {
        String hashHex = HexFormat.of().formatHex(event.hash().toByteArray());
        String key = prefix + hashHex.substring(0, 2) + "/" + hashHex;
        // Persist : 4-byte payload-length prefix + payload + signature
        byte[] payload = event.payload();
        byte[] sig = event.producerSignature();
        byte[] body = new byte[4 + payload.length + sig.length];
        body[0] = (byte) (payload.length >>> 24);
        body[1] = (byte) (payload.length >>> 16);
        body[2] = (byte) (payload.length >>> 8);
        body[3] = (byte) payload.length;
        System.arraycopy(payload, 0, body, 4, payload.length);
        System.arraycopy(sig, 0, body, 4 + payload.length, sig.length);
        try {
            s3.putObject(PutObjectRequest.builder()
                    .bucket(bucket).key(key)
                    .contentType("application/octet-stream")
                    .build(), RequestBody.fromBytes(body));
        } catch (RuntimeException e) {
            throw new UncheckedIOException(new java.io.IOException(
                    "S3 put failed for key " + key, e));
        }
    }

    @Override public void flush() { /* PutObject is synchronous */ }

    @Override public boolean supportsDelete() { return deleteSupported; }

    @Override
    public void delete(List<com.carvetrace.protocol.event.EventHash> hashes) {
        if (!deleteSupported) {
            throw new UnsupportedOperationException(sinkId + " constructed with delete disabled");
        }
        for (com.carvetrace.protocol.event.EventHash h : hashes) {
            String hashHex = HexFormat.of().formatHex(h.toByteArray());
            String key = prefix + hashHex.substring(0, 2) + "/" + hashHex;
            s3.deleteObject(DeleteObjectRequest.builder()
                    .bucket(bucket).key(key).build());
        }
    }

    @Override public void close() { s3.close(); }
}
