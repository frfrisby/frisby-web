package software.frisby.web.client;

import software.frisby.core.validation.Sequences;

import java.util.List;

/**
 * The request body for a {@code multipart/form-data} HTTP request.
 * <p>
 * A {@link FormData} is an ordered collection of {@link FormPart} instances.  Parts
 * are transmitted in the order they were provided; callers control the ordering.
 * <p>
 * Create an instance via {@link #of(FormPart...)} or {@link #of(List)}.
 *
 * <pre>{@code
 * // File only, from a local File — reopened on each retry attempt (see #isReplayable())
 * FormData formData = FormData.of(
 *         FormPart.file("file", new File("report.pdf"))
 * );
 *
 * // File with a JSON metadata entity and a plain-text scalar field
 * FormData formData = FormData.of(
 *         FormPart.file("file", new File("report.pdf"), MediaType.of("application/pdf")),
 *         FormPart.json("metadata", documentMetadata),
 *         FormPart.text("category", "invoices")
 * );
 * }</pre>
 *
 * @see FormPart
 * @see PostSpec#body(FormData)
 * @see PutSpec#body(FormData)
 */
public final class FormData {
    private static final String PARTS_ARGUMENT_NAME = "parts";

    private final List<FormPart> parts;

    private FormData(List<FormPart> parts) {
        this.parts = parts;
    }

    /**
     * Returns a new {@link FormData} containing the provided parts in the given order.
     * At least one part is required.
     *
     * @param parts The form parts; must not be empty.
     * @return A new {@link FormData} instance.
     * @throws software.frisby.core.validation.NullValueException       if {@code parts} is null.
     * @throws software.frisby.core.validation.MissingElementsException if {@code parts} is empty.
     * @throws software.frisby.core.validation.NullElementException     if any element of {@code parts} is null.
     */
    public static FormData of(FormPart... parts) {
        Sequences.notEmpty(PARTS_ARGUMENT_NAME, parts);

        return new FormData(List.of(parts));
    }

    /**
     * Returns a new {@link FormData} containing the provided parts in the given order.
     * At least one part is required.
     *
     * @param parts The form parts; must not be empty.
     * @return A new {@link FormData} instance.
     * @throws software.frisby.core.validation.NullValueException       if {@code parts} is null.
     * @throws software.frisby.core.validation.MissingElementsException if {@code parts} is empty.
     * @throws software.frisby.core.validation.NullElementException     if any element of {@code parts} is null.
     */
    public static FormData of(List<FormPart> parts) {
        Sequences.notEmpty(PARTS_ARGUMENT_NAME, parts);

        return new FormData(List.copyOf(parts));
    }

    /**
     * Returns the ordered list of parts that make up this multipart request body.
     *
     * @return An unmodifiable ordered list of {@link FormPart} instances.
     */
    public List<FormPart> parts() {
        return parts;
    }

    /**
     * Returns whether this form data's body can be safely rebuilt and resent on a
     * retry attempt.
     * <p>
     * A {@link FormData} is replayable when every part was created by a
     * {@link FormPart} factory method whose underlying content can be reopened or
     * re-read on each attempt — i.e. every part other than one created via
     * {@link FormPart#file(String, java.io.InputStream, String)} or
     * {@link FormPart#file(String, java.io.InputStream, String, MediaType)}.  A
     * single part backed by a caller-supplied {@link java.io.InputStream} can only
     * be read once, which makes the entire {@link FormData} non-replayable.
     *
     * @return {@code true} if this form data can be safely retried; {@code false} otherwise.
     */
    public boolean isReplayable() {
        return parts.stream().noneMatch(FormStreamPart.class::isInstance);
    }
}
