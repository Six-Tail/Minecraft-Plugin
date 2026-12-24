package kr.kkori.rpg.ui;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import kr.kkori.rpg.Text;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** 플러그인에 포함된 리소스팩을 작은 웹 서버로 제공하고 접속한 플레이어에게 적용한다. */
public final class ResourcePackHost implements Listener, AutoCloseable {

    private final byte[] pack;
    private final HttpServer server;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final ResourcePackRequest request;

    /** @param config config.yml의 resource-pack 구역 */
    public ResourcePackHost(byte[] pack, ConfigurationSection config) throws IOException {
        this.pack = pack;
        String hash = sha1(pack);
        // 팩이 바뀌면 hash도 바뀌므로 클라이언트가 예전 파일을 다시 쓰지 않는다
        this.request = ResourcePackRequest.resourcePackRequest()
                .packs(ResourcePackInfo.resourcePackInfo(UUID.nameUUIDFromBytes(hash.getBytes()),
                        URI.create(config.getString("url", "")), hash))
                .required(config.getBoolean("required"))
                .prompt(Text.of("<white>서버 전용 화폐 그림과 화면 디자인을 적용합니다."))
                .replace(true)
                .build();
        this.server = HttpServer.create(
                new InetSocketAddress(config.getString("bind", "127.0.0.1"), config.getInt("port")), 0);
        server.createContext("/", this::respond);
        server.setExecutor(executor);
        server.start();
    }

    /** path로 시작하는 파일을 뺀 리소스팩 */
    public static byte[] without(byte[] pack, String path) throws IOException {
        ByteArrayOutputStream result = new ByteArrayOutputStream(pack.length);
        try (ZipInputStream input = new ZipInputStream(new ByteArrayInputStream(pack));
             ZipOutputStream output = new ZipOutputStream(result)) {
            for (ZipEntry entry; (entry = input.getNextEntry()) != null; ) {
                if (!entry.getName().startsWith(path)) {
                    ZipEntry copy = new ZipEntry(entry.getName());
                    copy.setTime(entry.getTime()); // 시각이 달라지면 hash가 바뀌어 매번 다시 내려받는다
                    output.putNextEntry(copy);
                    input.transferTo(output);
                }
            }
        }
        return result.toByteArray();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.getPlayer().sendResourcePacks(request);
    }

    private void respond(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!exchange.getRequestMethod().equals("GET")) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            exchange.getResponseHeaders().set("Content-Type", "application/zip");
            exchange.sendResponseHeaders(200, pack.length);
            exchange.getResponseBody().write(pack);
        }
    }

    @Override
    public void close() {
        server.stop(0);
        executor.close();
    }

    private static String sha1(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // 모든 Java 구현이 SHA-1을 제공한다
        }
    }
}
