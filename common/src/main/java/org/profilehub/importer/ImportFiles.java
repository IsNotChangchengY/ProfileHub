package org.profilehub.importer;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;
import static java.nio.file.StandardOpenOption.*;

/** 智能导入的文件边界。只在已核对的父目录内创建新文件，不就地截断原件。 */
final class ImportFiles {
    private ImportFiles() {}

    static String hash(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    static void directory(Path path) throws IOException {
        Path absolute = path.toAbsolutePath().normalize();
        if (!Files.isDirectory(absolute, NOFOLLOW_LINKS) || !absolute.toRealPath().equals(absolute)) {
            throw new IOException("目录不存在或含链接：" + path);
        }
    }

    static Path child(Path parent, String name) throws IOException {
        directory(parent);
        Path child = parent.resolve(name);
        if (Files.notExists(child, NOFOLLOW_LINKS)) {
            Files.createDirectory(child);
        }
        directory(child);
        return child;
    }

    static String read(Path file) throws IOException {
        directory(file.toAbsolutePath().getParent());
        if (!Files.isRegularFile(file, NOFOLLOW_LINKS)) {
            throw new IOException("文件不存在或类型错误：" + file);
        }
        // 严格 UTF-8，拒绝无法无损写回的原文。打开时再次禁止跟随链接。
        try (var input = Files.newInputStream(file, NOFOLLOW_LINKS)) {
            return UTF_8.newDecoder().decode(ByteBuffer.wrap(input.readAllBytes())).toString();
        }
    }

    static void check(Path file, String expected) throws IOException {
        if (!read(file).equals(expected)) {
            throw new IOException("文件内容已变化：" + file);
        }
    }

    static void create(Path file, String text) throws IOException {
        directory(file.getParent());
        // 备份和临时文件包含玩家本地设置，避免在宽松的 umask 下扩大读取权限。
        var ownerOnly = PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"));
        var options = Set.of(CREATE_NEW, WRITE, NOFOLLOW_LINKS);
        var channel = file.getFileSystem().supportedFileAttributeViews().contains("posix")
                ? FileChannel.open(file, options, ownerOnly) : FileChannel.open(file, options);
        try (var out = channel) {
            var bytes = UTF_8.newEncoder().encode(CharBuffer.wrap(text));
            while (bytes.hasRemaining()) {
                out.write(bytes);
            }
            out.force(true);
        } catch (IOException failure) {
            try {
                discard(file);
            } catch (IOException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }
    }

    static Path temporary(Path target) {
        return target.resolveSibling(".profilehub-" + UUID.randomUUID() + ".tmp");
    }

    static void replace(Path temp, Path file) throws IOException {
        directory(file.getParent());
        if (!Files.isRegularFile(temp, NOFOLLOW_LINKS) || Files.isSymbolicLink(file)) {
            throw new IOException("替换路径不安全：" + file);
        }
        try {
            Files.move(temp, file, ATOMIC_MOVE, REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException unsupported) {
            Files.move(temp, file, REPLACE_EXISTING);
        }
    }

    static void discard(Path temp) throws IOException {
        directory(temp.getParent());
        Files.deleteIfExists(temp);
    }
}
