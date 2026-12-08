package software.frisby.web.client;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import software.frisby.core.validation.BlankValueException;
import software.frisby.core.validation.MissingElementsException;
import software.frisby.core.validation.NullValueException;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class FormDataAndFormPartTest {
    private static final String NULL_PARTS_MSG = "The 'parts' value is invalid. The value must not be null.";
    private static final String EMPTY_PARTS_MSG = "The 'parts' value is invalid. The value must not be empty.";
    private static final String NULL_NAME_MSG = "The 'name' value is invalid. The value must not be null.";
    private static final String NULL_STREAM_MSG = "The 'stream' value is invalid. The value must not be null.";
    private static final String NULL_FILE_MSG = "The 'file' value is invalid. The value must not be null.";
    private static final String NULL_CONTENT_TYPE_MSG = "The 'contentType' value is invalid. The value must not be null.";
    private static final String NULL_FILE_NAME_MSG = "The 'fileName' value is invalid. The value must not be null.";
    private static final String BLANK_FILE_NAME_MSG = "The 'fileName' value is invalid. The value must not contain only whitespace characters.";
    private static final String NULL_BODY_MSG = "The 'body' value is invalid. The value must not be null.";
    private static final String NULL_MEDIA_TYPE_MSG = "The 'mediaType' value is invalid. The value must not be null.";

    // -------------------------------------------------------------------------
    // FormData.of(FormPart...)
    // -------------------------------------------------------------------------

    @Nested
    class FormDataVarargs {
        @Test
        void nullArray_throwsNullValueException() {
            NullValueException ex = assertThrows(
                    NullValueException.class,
                    () -> FormData.of((FormPart[]) null)
            );

            assertEquals(NULL_PARTS_MSG, ex.getMessage());
        }

        @Test
        void emptyArray_throwsMissingElementsException() {
            MissingElementsException ex = assertThrows(
                    MissingElementsException.class,
                    () -> FormData.of(new FormPart[]{})
            );

            assertEquals(EMPTY_PARTS_MSG, ex.getMessage());
        }

        @Test
        void singlePart_isStored() {
            FormPart part = FormPart.text("field", "value");
            FormData data = FormData.of(part);

            assertEquals(1, data.parts().size());
            assertEquals(part, data.parts().get(0));
        }

        @Test
        void multipleParts_orderIsPreserved() {
            FormPart first = FormPart.text("first", "a");
            FormPart second = FormPart.text("second", "b");
            FormPart third = FormPart.text("third", "c");

            FormData data = FormData.of(first, second, third);

            assertEquals(List.of(first, second, third), data.parts());
        }
    }

    // -------------------------------------------------------------------------
    // FormData.of(List<FormPart>)
    // -------------------------------------------------------------------------

    @Nested
    class FormDataList {
        @Test
        void nullList_throwsNullValueException() {
            NullValueException ex = assertThrows(
                    NullValueException.class,
                    () -> FormData.of((List<FormPart>) null)
            );

            assertEquals(NULL_PARTS_MSG, ex.getMessage());
        }

        @Test
        void emptyList_throwsMissingElementsException() {
            MissingElementsException ex = assertThrows(
                    MissingElementsException.class,
                    () -> FormData.of(List.of())
            );

            assertEquals(EMPTY_PARTS_MSG, ex.getMessage());
        }

        @Test
        void list_preservesOrder() {
            FormPart a = FormPart.text("a", "1");
            FormPart b = FormPart.text("b", "2");

            FormData data = FormData.of(List.of(a, b));

            assertEquals(List.of(a, b), data.parts());
        }
    }

    // -------------------------------------------------------------------------
    // FormData.isReplayable
    // -------------------------------------------------------------------------

    @Nested
    class Replayability {
        @TempDir
        Path tempDir;

        @Test
        void scalarPartsOnly_isReplayable() {
            FormData data = FormData.of(
                    FormPart.text("category", "invoices"),
                    FormPart.json("metadata", new Object())
            );

            assertTrue(data.isReplayable());
        }

        @Test
        void fileBackedPartOnly_isReplayable() throws IOException {
            Path path = tempDir.resolve("report.pdf");
            Files.writeString(path, "content");

            FormData data = FormData.of(FormPart.file("file", path.toFile()));

            assertTrue(data.isReplayable());
        }

        @Test
        void streamBackedPart_isNotReplayable() {
            FormData data = FormData.of(
                    FormPart.file("file", new ByteArrayInputStream(new byte[]{1}), "report.pdf")
            );

            assertFalse(data.isReplayable());
        }

        @Test
        void mixOfFileAndStreamParts_isNotReplayable() throws IOException {
            Path path = tempDir.resolve("report.pdf");
            Files.writeString(path, "content");

            FormData data = FormData.of(
                    FormPart.file("file", path.toFile()),
                    FormPart.file("other", new ByteArrayInputStream(new byte[]{1}), "other.bin")
            );

            assertFalse(data.isReplayable());
        }
    }

    // -------------------------------------------------------------------------
    // FormPart.file(String, InputStream, String[, MediaType])
    // -------------------------------------------------------------------------

    @Nested
    class StreamFilePartFactory {
        @Test
        void file_noContentType_createsStreamPart() {
            var stream = new ByteArrayInputStream(new byte[]{1, 2, 3});
            FormPart part = FormPart.file("upload", stream, "report.pdf");

            assertInstanceOf(FormStreamPart.class, part);
            assertEquals("upload", part.name());
        }

        @Test
        void file_withContentType_contentTypeIsPresent() {
            var stream = new ByteArrayInputStream(new byte[]{1});
            FormPart part = FormPart.file("upload", stream, "data.json", MediaType.APPLICATION_JSON);

            assertInstanceOf(FormStreamPart.class, part);
            assertTrue(((FormStreamPart) part).contentType().isPresent());
            assertEquals(MediaType.APPLICATION_JSON, ((FormStreamPart) part).contentType().get());
        }

        @Test
        void file_withoutContentType_contentTypeIsEmpty() {
            var stream = new ByteArrayInputStream(new byte[]{1});
            FormPart part = FormPart.file("upload", stream, "file.bin");

            assertFalse(((FormStreamPart) part).contentType().isPresent());
        }

        @Test
        void file_nullName_throwsException() {
            NullValueException ex = assertThrows(
                    NullValueException.class,
                    () -> FormPart.file(null, new ByteArrayInputStream(new byte[]{}), "file.bin")
            );

            assertEquals(NULL_NAME_MSG, ex.getMessage());
        }

        @Test
        void file_nullStream_throwsNullValueException() {
            NullValueException ex = assertThrows(
                    NullValueException.class,
                    () -> FormPart.file("upload", (InputStream) null, "file.bin")
            );

            assertEquals(NULL_STREAM_MSG, ex.getMessage());
        }

        @Test
        void file_nullContentType_throwsNullValueException() {
            NullValueException ex = assertThrows(
                    NullValueException.class,
                    () -> FormPart.file("upload", new ByteArrayInputStream(new byte[]{}), "file.bin", null)
            );

            assertEquals(NULL_CONTENT_TYPE_MSG, ex.getMessage());
        }
    }

    // -------------------------------------------------------------------------
    // FormPart.file(String, File[, MediaType])
    // -------------------------------------------------------------------------

    @Nested
    class FileBackedFilePartFactory {
        @TempDir
        Path tempDir;

        @Test
        void file_noContentType_createsFilePart() throws IOException {
            File file = writeTempFile("report.pdf", "hello");
            FormPart part = FormPart.file("upload", file);

            assertInstanceOf(FormFilePart.class, part);
            assertEquals("upload", part.name());
            assertEquals("report.pdf", ((FormFilePart) part).fileName());
            assertFalse(((FormFilePart) part).contentType().isPresent());
        }

        @Test
        void file_withContentType_contentTypeIsPresent() throws IOException {
            File file = writeTempFile("data.json", "{}");
            FormPart part = FormPart.file("upload", file, MediaType.APPLICATION_JSON);

            assertInstanceOf(FormFilePart.class, part);
            assertTrue(((FormFilePart) part).contentType().isPresent());
            assertEquals(MediaType.APPLICATION_JSON, ((FormFilePart) part).contentType().get());
        }

        @Test
        void file_nullName_throwsNullValueException() throws IOException {
            File file = writeTempFile("file.bin", "x");

            NullValueException ex = assertThrows(
                    NullValueException.class,
                    () -> FormPart.file(null, file)
            );

            assertEquals(NULL_NAME_MSG, ex.getMessage());
        }

        @Test
        void file_nullFile_throwsNullValueException() {
            NullValueException ex = assertThrows(
                    NullValueException.class,
                    () -> FormPart.file("upload", (File) null)
            );

            assertEquals(NULL_FILE_MSG, ex.getMessage());
        }

        @Test
        void file_nullContentType_throwsNullValueException() throws IOException {
            File file = writeTempFile("file.bin", "x");

            NullValueException ex = assertThrows(
                    NullValueException.class,
                    () -> FormPart.file("upload", file, (MediaType) null)
            );

            assertEquals(NULL_CONTENT_TYPE_MSG, ex.getMessage());
        }

        @Test
        void file_doesNotExist_throwsIllegalArgumentException() {
            File missing = tempDir.resolve("missing.bin").toFile();

            assertThrows(
                    IllegalArgumentException.class,
                    () -> FormPart.file("upload", missing)
            );
        }

        @Test
        void file_isDirectory_throwsIllegalArgumentException() {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> FormPart.file("upload", tempDir.toFile())
            );
        }

        @Test
        void file_notReadable_throwsIllegalArgumentException() throws IOException {
            File file = writeTempFile("unreadable.bin", "x");
            assumeTrue(file.setReadable(false), "Unable to clear the readable bit on this file system.");
            assumeFalse(file.canRead(), "The current user can bypass file permissions (e.g. running as root).");

            try {
                assertThrows(
                        IllegalArgumentException.class,
                        () -> FormPart.file("upload", file)
                );
            } finally {
                file.setReadable(true);
            }
        }

        @Test
        void file_withFileName_noContentType_usesSuppliedFileName() throws IOException {
            File file = writeTempFile("tmp8f3a9c2b", "hello");
            FormPart part = FormPart.file("upload", file, "report.pdf");

            assertInstanceOf(FormFilePart.class, part);
            assertEquals("upload", part.name());
            assertEquals("report.pdf", ((FormFilePart) part).fileName());
            assertFalse(((FormFilePart) part).contentType().isPresent());
        }

        @Test
        void file_withFileNameAndContentType_usesSuppliedFileNameAndContentType() throws IOException {
            File file = writeTempFile("tmp8f3a9c2b", "{}");
            FormPart part = FormPart.file("upload", file, "data.json", MediaType.APPLICATION_JSON);

            assertInstanceOf(FormFilePart.class, part);
            assertEquals("data.json", ((FormFilePart) part).fileName());
            assertTrue(((FormFilePart) part).contentType().isPresent());
            assertEquals(MediaType.APPLICATION_JSON, ((FormFilePart) part).contentType().get());
        }

        @Test
        void file_withFileName_nullFileName_throwsNullValueException() throws IOException {
            File file = writeTempFile("file.bin", "x");

            NullValueException ex = assertThrows(
                    NullValueException.class,
                    () -> FormPart.file("upload", file, (String) null)
            );

            assertEquals(NULL_FILE_NAME_MSG, ex.getMessage());
        }

        @Test
        void file_withFileName_blankFileName_throwsBlankValueException() throws IOException {
            File file = writeTempFile("file.bin", "x");

            BlankValueException ex = assertThrows(
                    BlankValueException.class,
                    () -> FormPart.file("upload", file, " ")
            );

            assertEquals(BLANK_FILE_NAME_MSG, ex.getMessage());
        }

        @Test
        void file_withFileNameAndContentType_nullContentType_throwsNullValueException() throws IOException {
            File file = writeTempFile("file.bin", "x");

            NullValueException ex = assertThrows(
                    NullValueException.class,
                    () -> FormPart.file("upload", file, "file.bin", null)
            );

            assertEquals(NULL_CONTENT_TYPE_MSG, ex.getMessage());
        }

        @Test
        void file_withFileName_doesNotExist_throwsIllegalArgumentException() {
            File missing = tempDir.resolve("missing.bin").toFile();

            assertThrows(
                    IllegalArgumentException.class,
                    () -> FormPart.file("upload", missing, "report.pdf")
            );
        }

        private File writeTempFile(String name, String content) throws IOException {
            Path path = tempDir.resolve(name);
            Files.writeString(path, content);
            return path.toFile();
        }
    }

    // -------------------------------------------------------------------------
    // FormPart.json
    // -------------------------------------------------------------------------

    @Nested
    class JsonPartFactory {
        @Test
        void json_createsJsonPart() {
            Object body = new Object();
            FormPart part = FormPart.json("metadata", body);

            assertInstanceOf(FormJsonPart.class, part);
            assertEquals("metadata", part.name());
            assertEquals(body, ((FormJsonPart) part).body());
        }

        @Test
        void json_nullBody_throwsNullValueException() {
            NullValueException ex = assertThrows(
                    NullValueException.class,
                    () -> FormPart.json("metadata", null)
            );

            assertEquals(NULL_BODY_MSG, ex.getMessage());
        }
    }

    // -------------------------------------------------------------------------
    // FormPart.text
    // -------------------------------------------------------------------------

    @Nested
    class TextPartFactory {
        @Test
        void text_createsContentPartWithTextPlainMediaType() {
            FormPart part = FormPart.text("category", "invoices");

            assertInstanceOf(FormContentPart.class, part);
            assertEquals("category", part.name());
            assertEquals("invoices", ((FormContentPart) part).content());
            assertEquals(MediaType.TEXT_PLAIN, ((FormContentPart) part).mediaType());
        }

        @Test
        void text_nullName_throwsException() {
            NullValueException ex = assertThrows(
                    NullValueException.class,
                    () -> FormPart.text(null, "value")
            );

            assertEquals(NULL_NAME_MSG, ex.getMessage());
        }
    }

    // -------------------------------------------------------------------------
    // FormPart.entity
    // -------------------------------------------------------------------------

    @Nested
    class EntityPartFactory {
        @Test
        void entity_createsContentPartWithGivenMediaType() {
            FormPart part = FormPart.entity("data", "<root/>", MediaType.of("application/xml"));

            assertInstanceOf(FormContentPart.class, part);
            assertEquals("data", part.name());
            assertEquals("<root/>", ((FormContentPart) part).content());
            assertEquals(MediaType.of("application/xml"), ((FormContentPart) part).mediaType());
        }

        @Test
        void entity_nullMediaType_throwsNullValueException() {
            NullValueException ex = assertThrows(
                    NullValueException.class,
                    () -> FormPart.entity("data", "content", null)
            );

            assertEquals(NULL_MEDIA_TYPE_MSG, ex.getMessage());
        }
    }
}
