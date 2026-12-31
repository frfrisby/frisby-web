package software.frisby.web.client.test;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import software.frisby.core.validation.NullValueException;
import software.frisby.web.client.Client;
import software.frisby.web.client.ClientConfiguration;
import software.frisby.web.client.DeleteSpec;
import software.frisby.web.client.DownloadSpec;
import software.frisby.web.client.GetSpec;
import software.frisby.web.client.HeadSpec;
import software.frisby.web.client.PatchSpec;
import software.frisby.web.client.PostSpec;
import software.frisby.web.client.PutSpec;
import software.frisby.web.client.SseSpec;
import software.frisby.web.serial.GenericType;
import software.frisby.web.serial.JsonSerializer;

import java.net.URI;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Verifies {@link FakeClient} resolves each verb method to the spec supplied by the
 * corresponding builder method, invokes the supplier once per call, and throws
 * {@link UnsupportedOperationException} for any verb (or {@link
 * FakeClient#configuration()}) left unconfigured.
 */
class FakeClientTest {
    @Nested
    class Verbs {
        @Test
        void get_returnsSuppliedSpec() {
            GetSpec spec = FakeGetSpec.builder().build();
            Client client = FakeClient.builder().get(() -> spec).build();

            assertSame(spec, client.get());
        }

        @Test
        void get_unconfigured_throwsUnsupportedOperationException() {
            Client client = FakeClient.builder().build();

            assertThrows(UnsupportedOperationException.class, client::get);
        }

        @Test
        void post_returnsSuppliedSpec() {
            PostSpec spec = FakePostSpec.builder().build();
            Client client = FakeClient.builder().post(() -> spec).build();

            assertSame(spec, client.post());
        }

        @Test
        void post_unconfigured_throwsUnsupportedOperationException() {
            Client client = FakeClient.builder().build();

            assertThrows(UnsupportedOperationException.class, client::post);
        }

        @Test
        void put_returnsSuppliedSpec() {
            PutSpec spec = FakePutSpec.builder().build();
            Client client = FakeClient.builder().put(() -> spec).build();

            assertSame(spec, client.put());
        }

        @Test
        void put_unconfigured_throwsUnsupportedOperationException() {
            Client client = FakeClient.builder().build();

            assertThrows(UnsupportedOperationException.class, client::put);
        }

        @Test
        void patch_returnsSuppliedSpec() {
            PatchSpec spec = FakePatchSpec.builder().build();
            Client client = FakeClient.builder().patch(() -> spec).build();

            assertSame(spec, client.patch());
        }

        @Test
        void patch_unconfigured_throwsUnsupportedOperationException() {
            Client client = FakeClient.builder().build();

            assertThrows(UnsupportedOperationException.class, client::patch);
        }

        @Test
        void delete_returnsSuppliedSpec() {
            DeleteSpec spec = FakeDeleteSpec.builder().build();
            Client client = FakeClient.builder().delete(() -> spec).build();

            assertSame(spec, client.delete());
        }

        @Test
        void delete_unconfigured_throwsUnsupportedOperationException() {
            Client client = FakeClient.builder().build();

            assertThrows(UnsupportedOperationException.class, client::delete);
        }

        @Test
        void head_returnsSuppliedSpec() {
            HeadSpec spec = FakeHeadSpec.builder().build();
            Client client = FakeClient.builder().head(() -> spec).build();

            assertSame(spec, client.head());
        }

        @Test
        void head_unconfigured_throwsUnsupportedOperationException() {
            Client client = FakeClient.builder().build();

            assertThrows(UnsupportedOperationException.class, client::head);
        }

        @Test
        void sse_returnsSuppliedSpec() {
            SseSpec spec = FakeSseSpec.builder().build();
            Client client = FakeClient.builder().sse(() -> spec).build();

            assertSame(spec, client.sse());
        }

        @Test
        void sse_unconfigured_throwsUnsupportedOperationException() {
            Client client = FakeClient.builder().build();

            assertThrows(UnsupportedOperationException.class, client::sse);
        }

        @Test
        void download_returnsSuppliedSpec() {
            DownloadSpec spec = FakeDownloadSpec.builder().build();
            Client client = FakeClient.builder().download(() -> spec).build();

            assertSame(spec, client.download());
        }

        @Test
        void download_unconfigured_throwsUnsupportedOperationException() {
            Client client = FakeClient.builder().build();

            assertThrows(UnsupportedOperationException.class, client::download);
        }

        @Test
        void get_supplierInvokedOncePerCall() {
            int[] invocationCount = {0};
            Client client = FakeClient.builder()
                    .get(() -> {
                        invocationCount[0]++;
                        return FakeGetSpec.builder().build();
                    })
                    .build();

            client.get();
            client.get();

            assertEquals(2, invocationCount[0]);
        }
    }

    @Nested
    class Configuration {
        @Test
        void configured_returnsConfiguration() {
            ClientConfiguration configuration = ClientConfiguration.builder()
                    .uri(URI.create("https://example.com"))
                    .connectTimeout(Duration.ofSeconds(10))
                    .readTimeout(Duration.ofSeconds(30))
                    .serializer(new JsonSerializer() {
                        @Override
                        public byte[] serialize(Object value) {
                            throw new UnsupportedOperationException();
                        }

                        @Override
                        public <T> T deserialize(byte[] content, Class<T> type) {
                            throw new UnsupportedOperationException();
                        }

                        @Override
                        public <T> T deserialize(byte[] content, GenericType<T> genericType) {
                            throw new UnsupportedOperationException();
                        }
                    })
                    .build();
            Client client = FakeClient.builder().configuration(configuration).build();

            assertSame(configuration, client.configuration());
        }

        @Test
        void unconfigured_throwsUnsupportedOperationException() {
            Client client = FakeClient.builder().build();

            assertThrows(UnsupportedOperationException.class, client::configuration);
        }
    }

    @Nested
    class BuilderValidation {
        @Test
        void nullGetSupplier_throwsNullValueException() {
            FakeClient.Builder builder = FakeClient.builder();

            assertThrows(NullValueException.class, () -> builder.get(null));
        }

        @Test
        void nullConfiguration_throwsNullValueException() {
            FakeClient.Builder builder = FakeClient.builder();

            assertThrows(NullValueException.class, () -> builder.configuration(null));
        }
    }
}
