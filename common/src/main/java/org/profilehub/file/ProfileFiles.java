package org.profilehub.file;

import org.profilehub.importer.Comparison;
import org.profilehub.importer.ImportEnvironment;
import org.profilehub.importer.ImportService;
import org.profilehub.importer.LastImport;
import org.profilehub.importer.ProfileComparator;
import org.profilehub.parser.OptionsParser;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** 多个实例共享配置库，只有应用操作会写入本实例。 */
public final class ProfileFiles {
    private final Path root;
    private final Path options;

    public ProfileFiles(Path root, Path gameDirectory) {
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

    public void save(String name) throws IOException {
        Path target = file(name);
        if (!Files.isRegularFile(options)) {
            throw new IOException("Missing options.txt");
        }
        Files.createDirectories(root);
        OptionsParser.saveToJson(OptionsParser.parse(options), target);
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
        OptionsParser.applyToOptions(profile, options);
    }

    public void delete(String name) throws IOException {
        Files.delete(file(name));
    }
}
