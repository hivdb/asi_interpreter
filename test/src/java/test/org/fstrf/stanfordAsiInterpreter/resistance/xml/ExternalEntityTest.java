package test.org.fstrf.stanfordAsiInterpreter.resistance.xml;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicInteger;

import org.fstrf.stanfordAsiInterpreter.resistance.ASIParsingException;
import org.fstrf.stanfordAsiInterpreter.resistance.xml.XmlAsiTransformer;

import junit.framework.TestCase;

/**
 * Verifies that parsing algorithm XML never opens external resources other than
 * the DTDs bundled with this library.
 */
public class ExternalEntityTest extends TestCase {

    private static final String REJECTED = "External entities other than the ASI DTDs are not allowed";
    private static final String DTD_URL = "https://cms.hivdb.org/prod/downloads/asi/";

    private String validXml;
    private File localFile;

    @Override
    public void setUp() throws IOException {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("result_based_comments/KPL_1.1.xml")) {
            this.validXml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        this.localFile = File.createTempFile("asi-external", ".txt");
        Files.write(this.localFile.toPath(), "LOCALCONTENT".getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void tearDown() {
        this.localFile.delete();
    }

    private String withDoctype(String doctype) {
        String xml = this.validXml.replaceFirst("<!DOCTYPE[^>]*>", doctype);
        assertFalse("DOCTYPE was not replaced", xml.equals(this.validXml));
        return xml;
    }

    private static InputStream stream(String xml) {
        return new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8));
    }

    private static void assertRejected(String xml) {
        for (boolean validate : new boolean[] { true, false }) {
            XmlAsiTransformer transformer = new XmlAsiTransformer(validate);
            try {
                transformer.getAlgorithmInfo(stream(xml));
                fail("getAlgorithmInfo accepted an external entity, validate=" + validate);
            } catch (ASIParsingException e) {
                assertRejection(e);
            }
            try {
                transformer.transform(stream(xml));
                fail("transform accepted an external entity, validate=" + validate);
            } catch (ASIParsingException e) {
                assertRejection(e);
            }
        }
    }

    private static void assertRejection(ASIParsingException e) {
        assertNotNull(e.getCause());
        assertTrue(e.getCause().getMessage(), e.getCause().getMessage().contains(REJECTED));
    }

    private void assertAllFormsRejected(String uri) {
        String dtd = "<!DOCTYPE ALGORITHM SYSTEM \"" + DTD_URL + "ASI2.2.dtd\" [";
        // general entity
        assertRejected(withDoctype(dtd + "<!ENTITY ext SYSTEM \"" + uri + "\">]>")
                .replaceFirst("<ALGNAME>", "<ALGNAME>&ext;"));
        // parameter entity
        assertRejected(withDoctype(dtd + "<!ENTITY % ext SYSTEM \"" + uri + "\"> %ext;]>"));
        // external DTD subset
        assertRejected(withDoctype("<!DOCTYPE ALGORITHM SYSTEM \"" + uri + "\">"));
    }

    public void testLocalFilesAreNotOpened() {
        assertAllFormsRejected(this.localFile.toURI().toString());
    }

    public void testUrlsAreNotFetched() throws Exception {
        AtomicInteger connections = new AtomicInteger();
        try (ServerSocket server = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))) {
            // Close every connection at once, so a regression fails instead of waiting for a response.
            Thread listener = new Thread(() -> {
                try {
                    while (true) {
                        Socket socket = server.accept();
                        connections.incrementAndGet();
                        socket.close();
                    }
                } catch (IOException e) {
                    // the server socket was closed
                }
            });
            listener.setDaemon(true);
            listener.start();
            assertAllFormsRejected("http://127.0.0.1:" + server.getLocalPort() + "/external");
        }
        assertEquals("The parser connected to an external URL", 0, connections.get());
    }

    public void testBundledDtdsAreAccepted() throws ASIParsingException {
        assertFalse(new XmlAsiTransformer(true).transform(stream(this.validXml)).isEmpty());
        // The sample file only conforms to ASI 2.2, so the other versions are loaded without validation.
        for (String dtd : new String[] { "ASI.dtd", "ASI2.dtd", "ASI2.1.dtd", "ASI2.2.dtd", "ASI2.3.dtd" }) {
            String xml = this.validXml.replaceFirst("<!DOCTYPE[^>]*>",
                    "<!DOCTYPE ALGORITHM SYSTEM \"" + DTD_URL + dtd + "\">");
            assertFalse(dtd, new XmlAsiTransformer(false).transform(stream(xml)).isEmpty());
        }
    }
}
