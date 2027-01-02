package shop.mooho.myweb.storage.s3;
import shop.mooho.myweb.contracts.storage.ObjectStore;

import io.minio.*;
import java.io.ByteArrayInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import shop.mooho.myweb.common.ApiException;

@Component
public class MinioStore implements ObjectStore {
    private final MinioClient client;
    private final String bucket;
    private volatile boolean initialized;
    public MinioStore(@Value("${app.storage.endpoint}") String endpoint,
                      @Value("${app.storage.username}") String username,
                      @Value("${app.storage.password}") String password,
                      @Value("${app.storage.bucket}") String bucket) {
        this.client = MinioClient.builder().endpoint(endpoint).credentials(username,password).build();
        this.client.setTimeout(3000, 10000, 10000);
        this.bucket = bucket;
    }
    private synchronized void initialize() throws Exception {
        if (initialized) return;
        if (!client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
            client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
        }
        initialized = true;
    }
    @Override public boolean ready() {
        try { initialize(); return client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build()); }
        catch (Exception ex) { initialized = false; return false; }
    }
    @Override public void put(String key, byte[] bytes, String type) {
        try {
            initialize();
            client.putObject(PutObjectArgs.builder().bucket(bucket).object(key)
                .stream(new ByteArrayInputStream(bytes), (long) bytes.length, -1L).contentType(type).build());
        } catch(Exception ex) { throw new ApiException(503, "STORAGE_UNAVAILABLE"); }
    }
    @Override public byte[] get(String key) {
        try (var stream = client.getObject(GetObjectArgs.builder().bucket(bucket).object(key).build())) {
            return stream.readAllBytes();
        } catch(Exception ex) { throw new ApiException(503, "STORAGE_UNAVAILABLE"); }
    }
    @Override public void delete(String key) {
        try {
            initialize();
            client.removeObject(RemoveObjectArgs.builder().bucket(bucket).object(key).build());
        } catch(Exception ex) { throw new ApiException(503, "STORAGE_UNAVAILABLE"); }
    }
}
