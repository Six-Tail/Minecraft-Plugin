package kr.kkori.kingdom;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;

/** 진행 상황을 담는 파일. 잇따른 변경을 모아 전용 스레드에서 써서 서버를 멈추지 않는다. */
public final class SaveFile {

    private static final int DELAY = 20;

    private final Plugin plugin;
    private final Path path;
    private final Supplier<String> content;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(task -> new Thread(task, "Kingdom-Storage"));
    private boolean queued;

    /** @param content 파일에 쓸 지금의 내용. 메인 스레드에서 부른다. */
    public SaveFile(Plugin plugin, Path path, Supplier<String> content) {
        this.plugin = plugin;
        this.path = path;
        this.content = content;
    }

    /**
     * 파일이 있으면 읽는다.
     *
     * @throws IOException 파일이 깨졌거나 읽을 수 없을 때. 빈 상태로 시작하면 기록을 덮어쓰므로 켜지 않아야 한다.
     */
    public static void read(Path path, Consumer<ConfigurationSection> reader) throws IOException {
        if (!Files.exists(path)) {
            return;
        }
        YamlConfiguration data = new YamlConfiguration();
        try {
            data.loadFromString(Files.readString(path));
            reader.accept(data);
        } catch (InvalidConfigurationException | IllegalArgumentException e) {
            throw new IOException(path + " 파일을 읽을 수 없습니다.", e);
        }
    }

    /** 쓰는 도중에 서버가 꺼져도 이전 파일이 남도록 다 쓴 뒤에 바꿔치기한다. */
    static void write(Path path, String content) throws IOException {
        Files.createDirectories(path.getParent());
        Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
        Files.writeString(temporary, content);
        Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    /** 내용이 바뀌었으니 곧 저장한다. */
    public void changed() {
        if (!queued) {
            queued = true;
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                queued = false;
                String text = content.get();
                writer.execute(() -> save(text));
            }, DELAY);
        }
    }

    private void save(String text) {
        try {
            write(path, text);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, path.getFileName() + "을(를) 저장하지 못했습니다. 다음에 바뀔 때 다시 저장합니다.", e);
        }
    }

    /** 지금 상태를 저장하고 끝낸다. */
    public void close() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(10, TimeUnit.SECONDS)) {
                plugin.getLogger().warning(path.getFileName() + " 저장이 10초 안에 끝나지 않았습니다.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        save(content.get());
    }
}
