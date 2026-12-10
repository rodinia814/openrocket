package info.openrocket.core.file;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.document.OpenRocketDocumentFactory;
import info.openrocket.core.util.BaseTestCase;
import info.openrocket.core.util.TestRockets;

public class GeneralRocketSaverTest extends BaseTestCase {

	@TempDir
	Path tempDir;

	/**
	 * Cancelling a save interrupts the saving thread. An interrupted save must leave the existing file
	 * untouched and must not leave temporary files behind.
	 */
	@Test
	public void testInterruptedSaveKeepsExistingFile() throws Exception {
		File dest = tempDir.resolve("design.ork").toFile();
		byte[] original = "original design".getBytes(StandardCharsets.UTF_8);
		Files.write(dest.toPath(), original);

		OpenRocketDocument document = OpenRocketDocumentFactory.createDocumentFromRocket(
				TestRockets.makeEstesAlphaIII());

		Thread.currentThread().interrupt();
		try {
			assertThrows(InterruptedIOException.class, () -> new GeneralRocketSaver().save(dest, document));
		} finally {
			Thread.interrupted();
		}

		assertArrayEquals(original, Files.readAllBytes(dest.toPath()));
		String[] files = tempDir.toFile().list();
		assertEquals(1, files.length, "unexpected files left behind: " + String.join(", ", files));
	}

	@Test
	public void testSaveReplacesExistingFile() throws Exception {
		File dest = tempDir.resolve("design.ork").toFile();
		Files.write(dest.toPath(), "original design".getBytes(StandardCharsets.UTF_8));

		OpenRocketDocument document = OpenRocketDocumentFactory.createDocumentFromRocket(
				TestRockets.makeEstesAlphaIII());
		new GeneralRocketSaver().save(dest, document);

		assertTrue(dest.length() > "original design".length());
		assertEquals(1, tempDir.toFile().list().length);
	}
}
