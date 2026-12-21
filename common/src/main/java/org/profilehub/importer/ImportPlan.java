package org.profilehub.importer;

import com.google.gson.JsonPrimitive;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/** 只接受预览产生的完整原版差异。确认时还须用可信路径重新比较，不能仅信任调用方传入的状态。 */
public final class ImportPlan {
    private final Comparison preview;
    private final Map<String, OptionDiff> selected;
    private final AtomicBoolean consumed = new AtomicBoolean();

    public ImportPlan(Comparison preview, List<OptionDiff> selection) {
        if (preview.error() != null || preview.snapshot() == null || selection.isEmpty()) {
            throw new IllegalArgumentException("Missing preview or selection");
        }
        var changes = new HashMap<String, OptionDiff>();
        for (OptionDiff diff : selection) {
            if (diff.status() != DiffStatus.CHANGED || !ProfileReader.VANILLA.contains(diff.category())
                    || diff.path().size() != 1 || !preview.differences().contains(diff)
                    || changes.put(diff.path().getFirst(), diff) != null) {
                throw new IllegalArgumentException("Invalid or duplicate selection");
            }
        }
        this.preview = preview;
        selected = Map.copyOf(changes);
    }

    boolean consume() {
        return consumed.compareAndSet(false, true);
    }

    boolean matches(Comparison current) {
        return preview.equals(current);
    }

    int size() {
        return selected.size();
    }

    private String desired(OptionDiff diff) {
        String value = diff.profileValue().getAsString();
        if (diff.path().getFirst().equals("soundDevice")) {
            String device = ProfileValidator.validate("soundDevice", value, preview.snapshot().environment()).canonical();
            return new JsonPrimitive(device).toString();
        }
        return value;
    }

    // 仅替换第一个冒号后的值，分隔符、缩进和末尾空行都留在原位。
    String merge() throws IOException {
        String[] parts = preview.snapshot().original().splitWithDelimiters("\\r\\n|\\r|\\n", -1);
        var remaining = new HashMap<>(selected);
        for (int i = 0; i < parts.length; i += 2) {
            int colon = parts[i].indexOf(':');
            if (colon < 0) {
                continue;
            }
            String key = parts[i].substring(0, colon).stripLeading();
            OptionDiff diff = remaining.remove(key);
            if (diff != null) {
                parts[i] = parts[i].substring(0, colon + 1) + desired(diff);
            }
        }
        if (!remaining.isEmpty()) {
            throw new IOException("options.txt 缺少选中的设置");
        }
        return String.join("", parts);
    }

    // 整份文本由事务层逐字节核对。另行解析磁盘回读结果，确认每项只出现一次且编码正确。
    void verify(String text) throws IOException {
        var options = ProfileReader.options(text);
        for (OptionDiff diff : selected.values()) {
            if (!options.values(diff.path()).equals(List.of(new JsonPrimitive(desired(diff))))) {
                throw new IOException("options.txt 核验失败：" + diff.path().getFirst());
            }
        }
    }
}
