package org.profilehub.file;

import org.profilehub.importer.Comparison;
import org.profilehub.importer.ImportEnvironment;
import org.profilehub.importer.ImportService;
import org.profilehub.importer.LastImport;
import org.profilehub.importer.ProfileComparator;
import org.profilehub.parser.OptionsParser;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

/** 多个实例共享配置库，只有应用操作会写入本实例。 */
public final class ProfileFiles {
    private final Path root;
    private final Path options;
    private final Supplier<String> minecraftVersion;

    public ProfileFiles(Path root, Path gameDirectory) {
        this(root, gameDirectory, () -> null);
    }

    /** 初始化时游戏版本可能尚未就绪。仅在保存或旧版全量加载时查询。 */
    public ProfileFiles(Path root, Path gameDirectory, Supplier<String> minecraftVersion) {
        this.minecraftVersion = minecraftVersion;
        this.root = root;
        this.options = gameDirectory.resolve("options.txt");
    }

    public List<String> listNames() throws IOException {
        if (Files.notExists(root)) {
            return List.of();
        }
        try (var files = Files.list(root)) {
            return files.filter(file -> Files.isRegularFile(file, NOFOLLOW_LINKS))
                    .map(file -> file.getFileName().toString())
                    .filter(name -> name.endsWith(".json") && name.length() > 5)
                    .map(name -> name.substring(0, name.length() - 5))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .toList();
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
    }

    private Path file(String name) throws IOException {
        if (name.isBlank() || name.equals(".") || name.equals("..")
                || name.contains("/") || name.contains("\\") || name.contains(":")
                || name.chars().anyMatch(Character::isISOControl)) {
            throw new IOException("Invalid profile name");
        }
        try {
            Path path = root.resolve(name + ".json");
            if (Files.exists(path, NOFOLLOW_LINKS) && !Files.isRegularFile(path, NOFOLLOW_LINKS)) {
                throw new IOException("Profile must be a regular file");
            }
            return path;
        } catch (InvalidPathException e) {
            throw new IOException("Invalid profile name", e);
        }
    }

    private void checkLibrary() throws IOException {
        ImportService.checkLibrary(options.toAbsolutePath().getParent(), root);
        // 共享目录可能尚未创建。写前检查最近的现有祖先，防止经目录链接写入实例或备份。
        Path existing = root.toAbsolutePath().normalize();
        while (Files.notExists(existing, NOFOLLOW_LINKS)) {
            existing = existing.getParent();
        }
        if (!Files.isDirectory(existing, NOFOLLOW_LINKS) || !existing.toRealPath().equals(existing)) {
            throw new IOException("Invalid profile directory");
        }
    }

    public void save(String name) throws IOException {
        checkLibrary();
        Path target = file(name);
        if (!Files.isRegularFile(options, NOFOLLOW_LINKS)) {
            throw new IOException("Missing options.txt");
        }
        var result = OptionsParser.parse(options, minecraftVersion.get());
        Files.createDirectories(root);
        checkLibrary();
        if (Files.exists(target, NOFOLLOW_LINKS) && !Files.isWritable(target)) {
            throw new IOException("Profile is read-only");
        }
        // 同名保存不能截断硬链接指向的其他原件，序列化失败也要保留旧配置。
        Path temp = Files.createTempFile(root, ".profilehub-", ".tmp");
        try {
            OptionsParser.saveToJson(result, temp);
            try {
                Files.move(temp, target, ATOMIC_MOVE, REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public OptionsParser.Result load(String name) throws IOException {
        return OptionsParser.loadFromJson(file(name));
    }

    /** 只读比较复用配置名和实例路径约束，独立于全量加载与应用。 */
    public Comparison compare(String name, ImportEnvironment environment) {
        try {
            return ProfileComparator.compare(file(name), options, environment);
        } catch (IOException e) {
            return Comparison.failed(Comparison.FileError.UNREADABLE_PROFILE);
        }
    }

    public Optional<String> pendingImport() {
        return ImportService.pending(options.toAbsolutePath().getParent());
    }

    public LastImport lastImport() {
        return lastImport(null);
    }

    public LastImport lastImport(ImportEnvironment environment) {
        return LastImport.inspect(options.toAbsolutePath().getParent(), root, environment);
    }

    public void apply(OptionsParser.Result profile) throws IOException {
        // 旧版全量加载同样不能覆盖未核实的恢复现场。
        var pending = pendingImport();
        if (pending.isPresent()) {
            throw new IOException(pending.get());
        }
        String version = minecraftVersion.get();
        if (version != null && !"1.21.5".equals(version)) {
            throw new IOException("当前版本不能使用旧版全量加载。");
        }
        OptionsParser.applyToOptions(profile, options);
    }

    public String sourceHash(String name) throws IOException {
        checkLibrary();
        return ImportService.sourceHash(file(name));
    }

    public void delete(String name, String expectedHash) throws IOException {
        if (!sourceHash(name).equals(expectedHash)) {
            throw new IOException("Profile changed since preview");
        }
        Files.delete(file(name));
    }
}
