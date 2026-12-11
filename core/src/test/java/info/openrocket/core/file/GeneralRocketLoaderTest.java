package info.openrocket.core.file;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Module;
import com.google.inject.util.Modules;

import info.openrocket.core.ServicesForTesting;
import info.openrocket.core.database.ComponentPresetDao;
import info.openrocket.core.database.motor.MotorDatabase;
import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.document.StorageOptions;
import info.openrocket.core.file.openrocket.OpenRocketSaver;
import info.openrocket.core.file.openrocket.OpenRocketSaverTest;
import info.openrocket.core.logging.ErrorSet;
import info.openrocket.core.logging.WarningSet;
import info.openrocket.core.plugin.PluginModule;
import info.openrocket.core.startup.Application;
import info.openrocket.core.util.TestRockets;

/**
 * Loading of zip containers by {@link GeneralRocketLoader}.
 */
public class GeneralRocketLoaderTest {

	@TempDir
	Path tempDir;

	private static byte[] rocketXml;
	private static String rocketName;
	private static int stageCount;

	@BeforeAll
	public static void setup() throws IOException {
		Module dbOverrides = new AbstractModule() {
			@Override
			protected void configure() {
				bind(ComponentPresetDao.class).toProvider(new OpenRocketSaverTest.EmptyComponentDbProvider());
				bind(MotorDatabase.class).toProvider(new OpenRocketSaverTest.MotorDbProvider());
			}
		};
		Application.setInjector(Guice.createInjector(
				Modules.override(new ServicesForTesting()).with(dbOverrides), new PluginModule()));

		OpenRocketDocument doc = TestRockets.makeTestRocket_v105_withCustomExpression();
		rocketName = doc.getRocket().getName();
		stageCount = doc.getRocket().getChildCount();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		new OpenRocketSaver().save(out, doc, new StorageOptions(), new WarningSet(), new ErrorSet());
		rocketXml = out.toByteArray();
	}

	private File writeZip(Map<String, byte[]> entries) throws IOException {
		File file = tempDir.resolve("container.ork").toFile();
		try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
			for (Map.Entry<String, byte[]> e : entries.entrySet()) {
				zip.putNextEntry(new ZipEntry(e.getKey()));
				zip.write(e.getValue());
				zip.closeEntry();
			}
		}
		return file;
	}

	private static byte[] text(String s) {
		return s.getBytes(StandardCharsets.UTF_8);
	}

	@Test
	public void testZipWithDesignAsFirstEntryLoads() throws Exception {
		Map<String, byte[]> entries = new LinkedHashMap<>();
		entries.put("rocket.ork", rocketXml);
		entries.put("decals/image.png", text("not really a png"));

		OpenRocketDocument doc = new GeneralRocketLoader(writeZip(entries)).load();
		assertEquals(rocketName, doc.getRocket().getName());
		assertEquals(stageCount, doc.getRocket().getChildCount());
	}

	/**
	 * The design entry is found wherever it is in the container, as the loader's documentation states.
	 * Previously only the first entry was examined, and a container whose first entry was anything else
	 * silently loaded as an empty design.
	 */
	@Test
	public void testZipWithDesignAfterOtherEntriesLoads() throws Exception {
		Map<String, byte[]> entries = new LinkedHashMap<>();
		entries.put("preview.png", text("not really a png"));
		entries.put("decals/image.png", text("not really a png"));
		entries.put("rocket.ork", rocketXml);

		OpenRocketDocument doc = new GeneralRocketLoader(writeZip(entries)).load();
		assertEquals(rocketName, doc.getRocket().getName());
		assertEquals(stageCount, doc.getRocket().getChildCount());
	}

	@Test
	public void testZipWithDesignInFolderLoads() throws Exception {
		Map<String, byte[]> entries = new LinkedHashMap<>();
		entries.put("notes.txt", text("notes"));
		entries.put("designs/MyRocket.ORK", rocketXml);

		OpenRocketDocument doc = new GeneralRocketLoader(writeZip(entries)).load();
		assertEquals(rocketName, doc.getRocket().getName());
	}

	/**
	 * A container without a design must be reported as an error, not loaded as an empty design.
	 */
	@Test
	public void testZipWithoutDesignIsAnError() throws Exception {
		Map<String, byte[]> entries = new LinkedHashMap<>();
		entries.put("notes.txt", text("notes"));
		entries.put("decals/image.png", text("not really a png"));

		File file = writeZip(entries);
		assertThrows(RocketLoadException.class, () -> new GeneralRocketLoader(file).load());
	}
}
