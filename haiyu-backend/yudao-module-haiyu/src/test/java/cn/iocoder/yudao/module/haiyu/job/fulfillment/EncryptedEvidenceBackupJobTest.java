package cn.iocoder.yudao.module.haiyu.job.fulfillment;

import cn.iocoder.yudao.framework.tenant.core.service.TenantFrameworkService;
import cn.iocoder.yudao.module.haiyu.api.fulfillment.PrivateFileApi;
import cn.iocoder.yudao.module.haiyu.api.integration.DispatchLeaseApi;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderAccountService.Provider;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderCredentials;
import cn.iocoder.yudao.module.haiyu.service.provider.ProviderRuntime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 真实临时文件配合 SDK 替身，验证上传内容、租户边界与完成条件。 */
class EncryptedEvidenceBackupJobTest {

    private static final String KEY = "8/proof.bin";
    private final TenantFrameworkService tenants = mock(TenantFrameworkService.class);
    private final ProviderRuntime runtime = mock(ProviderRuntime.class);
    private final PrivateFileApi metadata = mock(PrivateFileApi.class);
    private final DispatchLeaseApi leases = mock(DispatchLeaseApi.class);
    private final S3Client storage = mock(S3Client.class);
    private final ProviderCredentials credentials = new ProviderCredentials(
            "test", "test", null, Map.of("bucket", "archive"));
    private EncryptedEvidenceBackupJob job;

    @TempDir
    Path directory;

    @BeforeEach
    void prepare() throws IOException {
        Files.createDirectory(directory.resolve("8"));
        Files.write(directory.resolve(KEY), new byte[60]);
        job = spy(new EncryptedEvidenceBackupJob(tenants, runtime, metadata, leases, directory.toString()));
        doReturn(storage).when(job).openClient(any());
        when(tenants.getTenantIdList()).thenReturn(List.of(8L));
        when(runtime.find("STORAGE")).thenReturn(Optional.of(route("v1")));
        when(runtime.use("STORAGE")).thenReturn(new ProviderRuntime.Access(route("v1"), credentials));
        when(metadata.pendingBackups(2)).thenReturn(List.of(new PrivateFileApi.Backup(3, KEY, 32L)));
        when(leases.claimBackup(2, 3)).thenReturn(4);
    }

    @Test
    void confirmsAfterCheckingRemoteObject() throws IOException {
        when(storage.headObject(any(HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(60L).build());
        job.backup();

        var request = ArgumentCaptor.forClass(PutObjectRequest.class);
        var body = ArgumentCaptor.forClass(RequestBody.class);
        var head = ArgumentCaptor.forClass(HeadObjectRequest.class);
        var sequence = inOrder(storage, leases);
        sequence.verify(storage).putObject(request.capture(), body.capture());
        sequence.verify(storage).headObject(head.capture());
        sequence.verify(leases).finishBackup(2, 3, 4);
        assertEquals(KEY, request.getValue().key());
        assertEquals("archive", request.getValue().bucket());
        assertEquals(KEY, head.getValue().key());
        assertEquals("archive", head.getValue().bucket());
        try (var input = body.getValue().contentStreamProvider().newStream()) {
            assertArrayEquals(Files.readAllBytes(directory.resolve(KEY)), input.readAllBytes());
        }
    }

    @Test
    void refusesTruncatedLocalCiphertext() throws IOException {
        Files.write(directory.resolve(KEY), new byte[59]);
        verifyNoUpload();
    }

    @Test
    void refusesOtherTenantPath() throws IOException {
        Files.createDirectory(directory.resolve("9"));
        Files.write(directory.resolve("9/proof.bin"), new byte[60]);
        when(metadata.pendingBackups(2)).thenReturn(List.of(new PrivateFileApi.Backup(3, "9/proof.bin", 32L)));
        verifyNoUpload();
    }

    @Test
    void stopsIfRouteChangedAfterClaim() {
        when(runtime.use("STORAGE")).thenReturn(new ProviderRuntime.Access(route("v2"), credentials));
        verifyNoUpload();
    }

    @Test
    void doesNotUploadWithoutLease() {
        when(leases.claimBackup(2, 3)).thenReturn(0);
        verifyNoUpload();
    }

    @Test
    void leavesShortRemoteObjectUnconfirmed() {
        when(storage.headObject(any(HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(59L).build());
        verifyUnconfirmed();
    }

    @Test
    void leavesUnknownRemoteResultUnconfirmed() {
        when(storage.headObject(any(HeadObjectRequest.class))).thenThrow(new IllegalStateException());
        verifyUnconfirmed();
    }

    private void verifyNoUpload() {
        job.backup();
        verifyNoInteractions(storage);
        verify(leases, never()).finishBackup(anyLong(), anyLong(), anyInt());
    }

    private void verifyUnconfirmed() {
        job.backup();
        verify(storage).headObject(any(HeadObjectRequest.class));
        verify(storage).close();
        verify(leases, never()).finishBackup(anyLong(), anyLong(), anyInt());
    }

    private ProviderRuntime.Route route(String version) {
        return new ProviderRuntime.Route(8, 2, "STORAGE", Provider.ALIYUN, version, "archive");
    }
}
