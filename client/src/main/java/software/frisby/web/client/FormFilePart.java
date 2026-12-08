package software.frisby.web.client;

import software.frisby.core.validation.Strings;
import software.frisby.core.validation.Values;

import java.io.File;
import java.util.Optional;

/**
 * A file part backed by a {@link File} on the local file system.
 * <p>
 * Unlike {@link FormStreamPart}, the underlying content can be reopened on each
 * request attempt (a fresh {@link java.io.FileInputStream} is opened whenever the
 * part is actually streamed), so a {@link FormData} containing only {@code
 * FormFilePart} and/or scalar parts is eligible for automatic retry — see
 * {@link FormData#isReplayable()}.
 * <p>
 * The file name used in the part's {@code Content-Disposition} header defaults to
 * {@link File#getName()} — the name of the file itself — unless an explicit
 * {@code fileName} is supplied, in which case the file is effectively renamed
 * in-flight.
 *
 * @see FormPart#file(String, File)
 * @see FormPart#file(String, File, MediaType)
 * @see FormPart#file(String, File, String)
 * @see FormPart#file(String, File, String, MediaType)
 */
final class FormFilePart implements FormPart {
    private static final String NAME_ARGUMENT_NAME = "name";
    private static final String FILE_ARGUMENT_NAME = "file";
    private static final String FILE_NAME_ARGUMENT_NAME = "fileName";

    private final String name;
    private final File file;
    private final String fileName;
    private final MediaType contentType;

    FormFilePart(String name, File file, MediaType contentType) {
        this(name, file, null, contentType);
    }

    FormFilePart(String name, File file, String fileName, MediaType contentType) {
        this.name = Strings.notBlank(NAME_ARGUMENT_NAME, name);
        this.file = validateFile(Values.notNull(FILE_ARGUMENT_NAME, file));

        String validatedFileName = Strings.optionalNotBlank(FILE_NAME_ARGUMENT_NAME, fileName);
        this.fileName = null != validatedFileName ? validatedFileName : this.file.getName();

        this.contentType = contentType;
    }

    private static File validateFile(File file) {
        if (!file.exists()) {
            throw new IllegalArgumentException(
                    "The 'file' value of '" + file + "' is invalid." +
                            " The file does not exist."
            );
        }

        if (!file.isFile()) {
            throw new IllegalArgumentException(
                    "The 'file' value of '" + file + "' is invalid." +
                            " The path does not reference a regular file."
            );
        }

        if (!file.canRead()) {
            throw new IllegalArgumentException(
                    "The 'file' value of '" + file + "' is invalid." +
                            " The file is not readable."
            );
        }

        return file;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String name() {
        return name;
    }

    /**
     * Returns the source file.
     * <p>
     * A fresh {@link java.io.FileInputStream} is opened from this file on every
     * request attempt, so the file must remain present and readable for the
     * lifetime of any retries.
     *
     * @return The source file.
     */
    File file() {
        return file;
    }

    /**
     * Returns the file name, including any extension (e.g. {@code "report.pdf"}) —
     * the explicitly supplied file name, or {@link File#getName()} of
     * {@link #file()} when none was supplied.
     *
     * @return The file name.
     */
    String fileName() {
        return fileName;
    }

    /**
     * Returns the explicitly specified {@code Content-Type} for this part, if any.
     * <p>
     * When present, this value is used directly as the part's {@code Content-Type}
     * header.  When empty, the client guesses the content type from the file name
     * extension, falling back to {@code application/octet-stream} for unrecognized
     * extensions.
     *
     * @return The explicit content type, or empty to use the guessed value.
     */
    Optional<MediaType> contentType() {
        return Optional.ofNullable(contentType);
    }
}
