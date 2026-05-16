/*
 * Copyright (c) 2026 Aryamind SARL. All rights reserved.
 *
 * This file is part of Carvetrace commercial software.
 * Use is governed by the proprietary license at the repository root
 * (see LICENSE file). Commercial license terms apply.
 *
 * Unauthorized copying, distribution, modification, or use of this
 * file, via any medium, is strictly prohibited.
 */
package com.carvetrace.witness.sink.s3;

import com.carvetrace.witness.core.CarvePackagerWriter;
import java.io.IOException;
import java.util.Objects;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * S3 (or S3-compatible) {@link CarvePackagerWriter}. Writes each {@code .ctp} as a single object via {@code
 * PutObject}; AWS already provides per-object atomicity at the S3 layer (a {@code PutObject} either
 * fully succeeds and the object is visible, or it fails and no partial object is exposed) so the
 * contract from {@link CarvePackagerWriter#write} is satisfied without a temp-key dance.
 *
 * <p>For larger {@code .ctp} files (post-MVP Witness configurations that batch many events per
 * file) the implementation switches to multipart upload to keep memory usage bounded. Multipart
 * fan-out lands in week-6 sub-prompt 06.02b.
 */
public final class S3CarvePackagerWriter implements CarvePackagerWriter {

    private final S3Client client;
    private final String bucket;
    private final String prefix;

    public S3CarvePackagerWriter(S3Client client, String bucket, String prefix) {
        this.client = Objects.requireNonNull(client, "client");
        this.bucket = Objects.requireNonNull(bucket, "bucket");
        this.prefix = prefix == null ? "" : prefix;
    }

    @Override
    public void write(String key, byte[] owpBytes) throws IOException {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(owpBytes, "owpBytes");
        String objectKey = prefix.isEmpty() ? key : prefix + key;
        try {
            client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(objectKey)
                            .contentType("application/carvetrace.witness.v1")
                            .build(),
                    RequestBody.fromBytes(owpBytes));
        } catch (RuntimeException e) {
            throw new IOException("S3 putObject failed for s3://" + bucket + "/" + objectKey, e);
        }
    }

    @Override
    public void close() {
        client.close();
    }
}
