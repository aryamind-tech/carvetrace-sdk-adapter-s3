/*
 * Copyright (c) 2026 Aryamind SARL
 * Licensed under the Apache License, Version 2.0
 */
package com.carvetrace.sdk.adapter.s3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.carvetrace.protocol.event.CarveEvent;
import com.carvetrace.protocol.event.EventHash;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;

class S3EventSinkTest {

    /** In-memory S3 stub that records puts. */
    static final class FakeS3Client implements S3Client {
        final List<String> puts = new ArrayList<>();
        final List<String> deletes = new ArrayList<>();
        @Override public String serviceName() { return "s3-fake"; }
        @Override public void close() { /* no-op */ }
        @Override public PutObjectResponse putObject(PutObjectRequest req, RequestBody body) {
            puts.add(req.bucket() + "/" + req.key());
            return PutObjectResponse.builder().build();
        }
        @Override public DeleteObjectResponse deleteObject(DeleteObjectRequest req) {
            deletes.add(req.bucket() + "/" + req.key());
            return DeleteObjectResponse.builder().build();
        }
    }

    private CarveEvent makeEvent(byte b) {
        byte[] hash = new byte[32];
        hash[0] = b;
        return new CarveEvent(
                new EventHash(hash), EventHash.GENESIS, 1L,
                new byte[32], new byte[32],
                ("payload-" + b).getBytes(), new byte[64], List.of());
    }

    @Test
    void sink_id_format() {
        S3EventSink sink = new S3EventSink(new FakeS3Client(), "bucket", "prefix");
        assertEquals("s3://bucket/prefix/", sink.sinkId());
    }

    @Test
    void write_calls_put_with_hash_prefix_key() {
        FakeS3Client client = new FakeS3Client();
        S3EventSink sink = new S3EventSink(client, "bucket", "events");
        sink.write(makeEvent((byte) 0xab));
        assertEquals(1, client.puts.size());
        // hash[0]=0xab, so prefix should be "ab/"
        assertTrue(client.puts.get(0).contains("events/ab/"));
    }

    @Test
    void delete_disabled_by_default() {
        S3EventSink sink = new S3EventSink(new FakeS3Client(), "b", "p");
        assertFalse(sink.supportsDelete());
        assertThrows(UnsupportedOperationException.class, () ->
                sink.delete(List.of(new EventHash(new byte[32]))));
    }

    @Test
    void delete_opt_in_works() {
        FakeS3Client client = new FakeS3Client();
        S3EventSink sink = new S3EventSink(client, "b", "p", true);
        assertTrue(sink.supportsDelete());
        sink.delete(List.of(new EventHash(new byte[32])));
        assertEquals(1, client.deletes.size());
    }
}
