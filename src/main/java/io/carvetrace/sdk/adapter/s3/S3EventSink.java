/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package io.carvetrace.sdk.adapter.s3;

import io.carvetrace.protocol.event.CarveEvent;
import io.carvetrace.sdk.adapter.EventSink;
import java.util.Objects;

/**
 * S3-compatible {@link EventSink} for CarveTrace : uploads each event (or .ctp archival package)
 * to an S3 bucket. Works with AWS S3, MinIO, and Azure Blob (via S3-compatible API).
 *
 * <p>REPACKAGING.FULL Step 11 reference impl. Apache 2.0. SCAFFOLD : awssdk dependency wiring +
 * multipart-upload optimization deferred to focused follow-up; this implementation throws on
 * write to surface the integration boundary.
 */
public final class S3EventSink implements EventSink {

    private final String bucket;
    private final String prefix;
    private final String sinkId;

    public S3EventSink(String bucket, String prefix) {
        this.bucket = Objects.requireNonNull(bucket, "bucket");
        this.prefix = prefix == null ? "" : prefix;
        this.sinkId = "s3://" + bucket + "/" + this.prefix;
    }

    @Override public String sinkId() { return sinkId; }

    @Override
    public void write(CarveEvent event) {
        throw new UnsupportedOperationException(
                "S3EventSink SCAFFOLD — implement awssdk PutObject per Step 11");
    }

    @Override public void flush() { /* no-op for one-event-at-a-time */ }
    @Override public void close() { /* no-op */ }
}
