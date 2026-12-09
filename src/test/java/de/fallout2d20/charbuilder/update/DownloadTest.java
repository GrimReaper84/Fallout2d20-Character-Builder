package de.fallout2d20.charbuilder.update;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Downloads from a local HTTP server; no test uses the internet. */
class DownloadTest {

  private static final byte[] CONTENT = "release file ".repeat(20_000).getBytes(StandardCharsets.US_ASCII);
  private static final String NAME = "Fallout2d20CharacterBuilder-1.6.0.msi";

  @TempDir Path folder;
  private HttpServer server;
  private final HttpClient client = HttpClient.newHttpClient();
  private final CountDownLatch release = new CountDownLatch(1);

  @BeforeEach
  void startServer() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext("/file", exchange -> {
      exchange.sendResponseHeaders(200, CONTENT.length);
      try (OutputStream out = exchange.getResponseBody()) {
        out.write(CONTENT);
      }
    });
    server.createContext("/broken", exchange -> {
      exchange.sendResponseHeaders(200, CONTENT.length);
      exchange.getResponseBody().write(CONTENT, 0, CONTENT.length / 2);
      exchange.close();
    });
    server.createContext("/slow", exchange -> {
      exchange.sendResponseHeaders(200, CONTENT.length);
      OutputStream out = exchange.getResponseBody();
      out.write(CONTENT, 0, 64 * 1024);
      out.flush();
      try {
        release.await(10, TimeUnit.SECONDS);
      } catch (InterruptedException _) {
        Thread.currentThread().interrupt();
      }
      exchange.close();
    });
    server.createContext("/missing", exchange -> {
      exchange.sendResponseHeaders(404, -1);
      exchange.close();
    });
    server.start();
  }

  @AfterEach
  void stopServer() {
    release.countDown();
    server.stop(0);
    client.close();
  }

  private String url(String path) {
    return "http://localhost:" + server.getAddress().getPort() + path;
  }

  private static String sha256(byte[] bytes) throws Exception {
    return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
  }

  private ReleaseFile file(String path, String sha256) {
    return new ReleaseFile(NAME, url(path), CONTENT.length, sha256);
  }

  private List<Path> files() throws IOException {
    try (Stream<Path> list = Files.list(folder)) {
      return list.toList();
    }
  }

  @Test
  void downloadsAndChecksTheFile() throws Exception {
    List<Long> progress = new ArrayList<>();
    Downloaded result = assertInstanceOf(Downloaded.class,
        Download.run(client, file("/file", sha256(CONTENT)), folder, progress::add, () -> false));
    assertEquals(folder.resolve(NAME), result.file());
    assertFalse(result.reused());
    assertArrayEquals(CONTENT, Files.readAllBytes(result.file()));
    assertEquals((long) CONTENT.length, progress.getLast());
    assertEquals(List.of(folder.resolve(NAME)), files());
  }

  @Test
  void reusesAVerifiedFileAndKeepsOthers() throws Exception {
    Files.write(folder.resolve(NAME), CONTENT);
    Downloaded reused = assertInstanceOf(Downloaded.class,
        Download.run(client, file("/file", sha256(CONTENT)), folder, _ -> { }, () -> false));
    assertTrue(reused.reused());

    Files.writeString(folder.resolve(NAME), "something else");
    Downloaded fresh = assertInstanceOf(Downloaded.class,
        Download.run(client, file("/file", sha256(CONTENT)), folder, _ -> { }, () -> false));
    assertEquals(folder.resolve("Fallout2d20CharacterBuilder-1.6.0 (1).msi"), fresh.file());
    assertEquals("something else", Files.readString(folder.resolve(NAME)));
  }

  @Test
  void wrongChecksumLeavesNoFile() throws Exception {
    assertInstanceOf(DownloadFailed.class,
        Download.run(client, file("/file", sha256(new byte[] {1})), folder, _ -> { }, () -> false));
    assertEquals(List.of(), files());
  }

  @Test
  void httpErrorFails() throws Exception {
    DownloadFailed result = assertInstanceOf(DownloadFailed.class,
        Download.run(client, file("/missing", sha256(CONTENT)), folder, _ -> { }, () -> false));
    assertTrue(result.reason().contains("404"), result.reason());
    assertEquals(List.of(), files());
  }

  @Test
  void cancelLeavesNoFile() throws Exception {
    List<Long> progress = new ArrayList<>();
    assertInstanceOf(DownloadCancelled.class,
        Download.run(client, file("/file", sha256(CONTENT)), folder, progress::add, () -> !progress.isEmpty()));
    assertEquals(List.of(), files());
  }

  @Test
  void freeNameCountsUp() throws Exception {
    assertEquals(folder.resolve(NAME), DownloadTarget.free(folder, NAME));
    Files.writeString(folder.resolve(NAME), "x");
    Files.writeString(folder.resolve("Fallout2d20CharacterBuilder-1.6.0 (1).msi"), "x");
    assertEquals(folder.resolve("Fallout2d20CharacterBuilder-1.6.0 (2).msi"), DownloadTarget.free(folder, NAME));
  }

  @Test
  void leftoverPartFileKeepsItsName() throws Exception {
    Files.writeString(folder.resolve(NAME + ".part"), "x");
    assertEquals(folder.resolve("Fallout2d20CharacterBuilder-1.6.0 (1).msi"), DownloadTarget.free(folder, NAME));
  }

  /** A full disk or a missing folder is a problem of the folder, not of the connection. */
  @Test
  void writeErrorNamesTheFolder() throws Exception {
    Path missing = folder.resolve("missing");
    DownloadFailed result = assertInstanceOf(DownloadFailed.class,
        Download.run(client, file("/file", sha256(CONTENT)), missing, _ -> { }, () -> false));
    assertTrue(result.reason().contains("could not be saved"), result.reason());
  }

  @Test
  void brokenConnectionIsNamedAsSuch() throws Exception {
    DownloadFailed result = assertInstanceOf(DownloadFailed.class,
        Download.run(client, file("/broken", sha256(CONTENT)), folder, _ -> { }, () -> false));
    assertTrue(result.reason().contains("broke off"), result.reason());
    assertEquals(List.of(), files());
  }

  @Test
  void moreDataThanAnnouncedStops() throws Exception {
    ReleaseFile small = new ReleaseFile(NAME, url("/file"), 1000, sha256(CONTENT));
    assertInstanceOf(DownloadFailed.class, Download.run(client, small, folder, _ -> { }, () -> false));
    assertEquals(List.of(), files());
  }

  /** The dialog cancels by interrupting the thread, which may be waiting for data. */
  @Test
  void interruptWhileWaitingCancels() throws Exception {
    AtomicBoolean cancelled = new AtomicBoolean();
    CountDownLatch started = new CountDownLatch(1);
    AtomicReference<DownloadResult> result = new AtomicReference<>();
    ReleaseFile slow = file("/slow", sha256(CONTENT));
    Thread download = new Thread(() -> result.set(Download.run(client, slow, folder, _ -> started.countDown(),
        cancelled::get)));
    download.start();
    assertTrue(started.await(10, TimeUnit.SECONDS));
    cancelled.set(true);
    download.interrupt();
    download.join(10_000);
    assertFalse(download.isAlive());
    assertInstanceOf(DownloadCancelled.class, result.get());
    assertEquals(List.of(), files());
  }
}
