package info.openrocket.core.file.openrocket.importt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.file.GeneralRocketLoader;
import info.openrocket.core.file.GeneralRocketSaver;
import info.openrocket.core.file.openrocket.ExampleFilesTest;
import info.openrocket.core.rocketcomponent.Rocket;

/**
 * The {@code .ork} reader's field table ({@link DocumentConfig#setters}) is covered by a set of fixture files, and
 * reading, writing and reading again keeps every stored field. The fixtures are the bundled examples and a
 * supplementary design ({@link OrkStoredFields#supplementaryDesign}) for the fields they leave out, so that a field
 * the reader handles but the saver drops, or writes differently, is caught.
 */
public class OrkFieldCoverageTest {
	private static final String EXAMPLES = "src/main/resources/datafiles/examples/";

	@TempDir
	static Path tempDir;

	@BeforeAll
	public static void setUp() throws Exception {
		ExampleFilesTest.setUp();
	}

	@AfterAll
	public static void tearDown() {
		ExampleFilesTest.tearDown();
	}

	/** The fixture files: every bundled example and the supplementary design. */
	static List<File> fixtures() throws Exception {
		List<File> files = new ArrayList<>();
		File[] examples = new File(EXAMPLES).listFiles((d, n) -> n.endsWith(".ork"));
		java.util.Arrays.sort(examples);
		files.addAll(List.of(examples));
		File supplementary = tempDir.resolve("Field coverage fixture.ork").toFile();
		if (!supplementary.exists()) {
			OpenRocketDocument doc = OrkStoredFields.supplementaryDesign(new File(EXAMPLES + "A simple model rocket.ork"));
			new GeneralRocketSaver().save(supplementary, doc);
		}
		files.add(supplementary);
		return files;
	}

	static Stream<File> fixtureStream() throws Exception {
		return fixtures().stream();
	}

	@Test
	public void testEveryReaderFieldIsCovered() throws Exception {
		Set<String> covered = new TreeSet<>();
		for (File f : fixtures()) {
			try (ZipFile zip = new ZipFile(f)) {
				ZipEntry entry = zip.getEntry("rocket.ork");
				try (InputStream in = zip.getInputStream(entry)) {
					collect(DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(in)
							.getDocumentElement(), covered);
				}
			}
		}
		Set<String> missing = new TreeSet<>();
		for (Map.Entry<String, Setter> e : DocumentConfig.setters.entrySet()) {
			// a null setter marks an element that is deliberately rejected for that class
			if (e.getValue() != null && !covered.contains(e.getKey()) && !LEGACY_ONLY.contains(e.getKey())) {
				missing.add(e.getKey());
			}
		}
		assertTrue(missing.isEmpty(), "reader fields no fixture covers: " + missing);
	}

	/**
	 * Fields the reader accepts from older files but the current saver never writes. Their values are checked by
	 * {@code LegacyOrkFieldsTest} instead.
	 */
	static final Set<String> LEGACY_ONLY = Set.of("RocketComponent:overridesubcomponents",
			// reachable only for a bulkhead, whose inner radius the saver does not write
			"RadiusRingComponent:innerradius");

	/** Records the setter key each child element of a component element resolves to. */
	private static void collect(Element element, Set<String> covered) {
		Class<?> cls = null;
		if (element.getTagName().equals("rocket")) {
			cls = Rocket.class;
		} else if (DocumentConfig.constructors.containsKey(element.getTagName())) {
			cls = DocumentConfig.constructors.get(element.getTagName()).getDeclaringClass();
		}
		if (cls != null) {
			for (Node n = element.getFirstChild(); n != null; n = n.getNextSibling()) {
				if (n instanceof Element) {
					String child = ((Element) n).getTagName();
					for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
						String key = c.getSimpleName() + ":" + child;
						if (DocumentConfig.setters.containsKey(key)) {
							covered.add(key);
							break;
						}
					}
				}
			}
		}
		for (Node n = element.getFirstChild(); n != null; n = n.getNextSibling()) {
			if (n instanceof Element) {
				collect((Element) n, covered);
			}
		}
	}

	@ParameterizedTest
	@MethodSource("fixtureStream")
	public void testRoundTripKeepsEveryField(File fixture) throws Exception {
		OpenRocketDocument first = new GeneralRocketLoader(fixture).load();
		File saved = tempDir.resolve("roundtrip-" + fixture.getName()).toFile();
		new GeneralRocketSaver().save(saved, first);
		OpenRocketDocument second = new GeneralRocketLoader(saved).load();

		Map<String, Map<String, Object>> before = OrkStoredFields.dump(first.getRocket());
		Map<String, Map<String, Object>> after = OrkStoredFields.dump(second.getRocket());
		assertEquals(before.keySet(), after.keySet(), "components");
		for (String id : before.keySet()) {
			assertEquals(before.get(id), after.get(id), "fields of " + before.get(id).get("name"));
		}
	}

	/**
	 * The supplementary design, built in memory, reads back from its saved file with every stored field: unlike
	 * the round trip of a saved fixture, this also catches a field the saver does not write at all.
	 */
	@Test
	public void testSupplementaryDesignSurvivesSaving() throws Exception {
		OpenRocketDocument built = OrkStoredFields.supplementaryDesign(new File(EXAMPLES + "A simple model rocket.ork"));
		File saved = tempDir.resolve("supplementary-saved.ork").toFile();
		new GeneralRocketSaver().save(saved, built);
		OpenRocketDocument loaded = new GeneralRocketLoader(saved).load();

		Map<String, Map<String, Object>> before = OrkStoredFields.dump(built.getRocket());
		Map<String, Map<String, Object>> after = OrkStoredFields.dump(loaded.getRocket());
		assertEquals(before.keySet(), after.keySet(), "components");
		for (String id : before.keySet()) {
			assertEquals(before.get(id), after.get(id), "fields of " + before.get(id).get("name"));
		}
	}
}
