package software.frisby.web.client.test;

import software.frisby.core.validation.Values;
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

import java.util.function.Supplier;

/**
 * A fake {@link Client} backed entirely by caller-supplied {@code Supplier}s of
 * {@code Fake*Spec} instances, with no real HTTP call.
 * <p>
 * Construct with {@link #builder()} and configure a supplier for each verb the code
 * under test actually invokes — {@link Builder#get(Supplier)}, {@link
 * Builder#post(Supplier)}, {@link Builder#put(Supplier)}, {@link
 * Builder#patch(Supplier)}, {@link Builder#delete(Supplier)}, {@link
 * Builder#head(Supplier)}, {@link Builder#sse(Supplier)}, and {@link
 * Builder#download(Supplier)}. A supplier is invoked once per matching call ({@link
 * #get()}, {@link #post()}, etc.), so the same spec instance can be returned every
 * time (to assert against after the fact) or a fresh one can be built per call.
 * Calling a verb method with no supplier configured throws {@link
 * UnsupportedOperationException}.
 * <p>
 * {@link #configuration()} throws {@link UnsupportedOperationException} unless a
 * {@link ClientConfiguration} was supplied via {@link
 * Builder#configuration(ClientConfiguration)}.
 *
 * <pre>{@code
 * FakeGetSpec spec = FakeGetSpec.builder()
 *         .response(FakeHttpResponse.<User>builder().statusCode(200).body(user).build())
 *         .build();
 *
 * Client client = FakeClient.builder()
 *         .get(() -> spec)
 *         .build();
 *
 * User result = new DefaultUserClient(client).getUser(userId);
 *
 * assertEquals("/users/{id}", spec.recordedPath().orElseThrow());
 * }</pre>
 *
 * @see FakeGetSpec
 * @see FakePostSpec
 * @see FakePutSpec
 * @see FakePatchSpec
 * @see FakeDeleteSpec
 * @see FakeHeadSpec
 * @see FakeSseSpec
 * @see FakeDownloadSpec
 */
public final class FakeClient implements Client {
    private static final String CONFIGURATION_UNSUPPORTED_MESSAGE =
            "No ClientConfiguration configured; call Builder.configuration(ClientConfiguration) first.";

    private final Supplier<GetSpec> getSupplier;
    private final Supplier<PostSpec> postSupplier;
    private final Supplier<PutSpec> putSupplier;
    private final Supplier<PatchSpec> patchSupplier;
    private final Supplier<DeleteSpec> deleteSupplier;
    private final Supplier<HeadSpec> headSupplier;
    private final Supplier<SseSpec> sseSupplier;
    private final Supplier<DownloadSpec> downloadSupplier;
    private final ClientConfiguration configuration;

    private FakeClient(Builder builder) {
        this.getSupplier = builder.getSupplier;
        this.postSupplier = builder.postSupplier;
        this.putSupplier = builder.putSupplier;
        this.patchSupplier = builder.patchSupplier;
        this.deleteSupplier = builder.deleteSupplier;
        this.headSupplier = builder.headSupplier;
        this.sseSupplier = builder.sseSupplier;
        this.downloadSupplier = builder.downloadSupplier;
        this.configuration = builder.configuration;
    }

    /**
     * Returns a new builder for constructing a {@link FakeClient}.
     *
     * @return A new {@link Builder}.
     */
    public static Builder builder() {
        return new Builder();
    }

    @Override
    public GetSpec get() {
        return resolve(getSupplier, "get");
    }

    @Override
    public PostSpec post() {
        return resolve(postSupplier, "post");
    }

    @Override
    public PutSpec put() {
        return resolve(putSupplier, "put");
    }

    @Override
    public PatchSpec patch() {
        return resolve(patchSupplier, "patch");
    }

    @Override
    public DeleteSpec delete() {
        return resolve(deleteSupplier, "delete");
    }

    @Override
    public HeadSpec head() {
        return resolve(headSupplier, "head");
    }

    @Override
    public SseSpec sse() {
        return resolve(sseSupplier, "sse");
    }

    @Override
    public DownloadSpec download() {
        return resolve(downloadSupplier, "download");
    }

    @Override
    public ClientConfiguration configuration() {
        if (null == configuration) {
            throw new UnsupportedOperationException(CONFIGURATION_UNSUPPORTED_MESSAGE);
        }

        return configuration;
    }

    private static <T> T resolve(Supplier<T> supplier, String verb) {
        if (null == supplier) {
            throw new UnsupportedOperationException(
                    "No " + verb + " spec configured; call Builder." + verb + "(Supplier) first.");
        }

        return supplier.get();
    }

    /**
     * A fluent builder for configuring and constructing a {@link FakeClient}.
     *
     * @see FakeClient#builder()
     */
    public static final class Builder {
        private static final String SUPPLIER_ARGUMENT_NAME = "supplier";
        private static final String CONFIGURATION_ARGUMENT_NAME = "configuration";

        private Supplier<GetSpec> getSupplier;
        private Supplier<PostSpec> postSupplier;
        private Supplier<PutSpec> putSupplier;
        private Supplier<PatchSpec> patchSupplier;
        private Supplier<DeleteSpec> deleteSupplier;
        private Supplier<HeadSpec> headSupplier;
        private Supplier<SseSpec> sseSupplier;
        private Supplier<DownloadSpec> downloadSupplier;
        private ClientConfiguration configuration;

        private Builder() {
            this.getSupplier = null;
            this.postSupplier = null;
            this.putSupplier = null;
            this.patchSupplier = null;
            this.deleteSupplier = null;
            this.headSupplier = null;
            this.sseSupplier = null;
            this.downloadSupplier = null;
            this.configuration = null;
        }

        /**
         * Configures the supplier invoked by {@link #get()}.
         *
         * @param supplier Supplies the {@link GetSpec} to return; typically a {@link FakeGetSpec}.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code supplier} is null.
         */
        public Builder get(Supplier<GetSpec> supplier) {
            this.getSupplier = Values.notNull(SUPPLIER_ARGUMENT_NAME, supplier);
            return this;
        }

        /**
         * Configures the supplier invoked by {@link #post()}.
         *
         * @param supplier Supplies the {@link PostSpec} to return; typically a {@link FakePostSpec}.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code supplier} is null.
         */
        public Builder post(Supplier<PostSpec> supplier) {
            this.postSupplier = Values.notNull(SUPPLIER_ARGUMENT_NAME, supplier);
            return this;
        }

        /**
         * Configures the supplier invoked by {@link #put()}.
         *
         * @param supplier Supplies the {@link PutSpec} to return; typically a {@link FakePutSpec}.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code supplier} is null.
         */
        public Builder put(Supplier<PutSpec> supplier) {
            this.putSupplier = Values.notNull(SUPPLIER_ARGUMENT_NAME, supplier);
            return this;
        }

        /**
         * Configures the supplier invoked by {@link #patch()}.
         *
         * @param supplier Supplies the {@link PatchSpec} to return; typically a {@link FakePatchSpec}.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code supplier} is null.
         */
        public Builder patch(Supplier<PatchSpec> supplier) {
            this.patchSupplier = Values.notNull(SUPPLIER_ARGUMENT_NAME, supplier);
            return this;
        }

        /**
         * Configures the supplier invoked by {@link #delete()}.
         *
         * @param supplier Supplies the {@link DeleteSpec} to return; typically a {@link FakeDeleteSpec}.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code supplier} is null.
         */
        public Builder delete(Supplier<DeleteSpec> supplier) {
            this.deleteSupplier = Values.notNull(SUPPLIER_ARGUMENT_NAME, supplier);
            return this;
        }

        /**
         * Configures the supplier invoked by {@link #head()}.
         *
         * @param supplier Supplies the {@link HeadSpec} to return; typically a {@link FakeHeadSpec}.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code supplier} is null.
         */
        public Builder head(Supplier<HeadSpec> supplier) {
            this.headSupplier = Values.notNull(SUPPLIER_ARGUMENT_NAME, supplier);
            return this;
        }

        /**
         * Configures the supplier invoked by {@link #sse()}.
         *
         * @param supplier Supplies the {@link SseSpec} to return; typically a {@link FakeSseSpec}.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code supplier} is null.
         */
        public Builder sse(Supplier<SseSpec> supplier) {
            this.sseSupplier = Values.notNull(SUPPLIER_ARGUMENT_NAME, supplier);
            return this;
        }

        /**
         * Configures the supplier invoked by {@link #download()}.
         *
         * @param supplier Supplies the {@link DownloadSpec} to return; typically a {@link FakeDownloadSpec}.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code supplier} is null.
         */
        public Builder download(Supplier<DownloadSpec> supplier) {
            this.downloadSupplier = Values.notNull(SUPPLIER_ARGUMENT_NAME, supplier);
            return this;
        }

        /**
         * Configures the {@link ClientConfiguration} returned by {@link #configuration()}.
         * <p>
         * Optional; if never called, {@link #configuration()} throws {@link
         * UnsupportedOperationException}.
         *
         * @param configuration The configuration to return.
         * @return This builder instance.
         * @throws software.frisby.core.validation.NullValueException if {@code configuration} is null.
         */
        public Builder configuration(ClientConfiguration configuration) {
            this.configuration = Values.notNull(CONFIGURATION_ARGUMENT_NAME, configuration);
            return this;
        }

        /**
         * Builds the {@link FakeClient} instance.
         *
         * @return A new {@link FakeClient}.
         */
        public FakeClient build() {
            return new FakeClient(this);
        }
    }
}
