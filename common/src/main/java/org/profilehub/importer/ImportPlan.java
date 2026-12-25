package org.profilehub.importer;

import com.google.gson.JsonPrimitive;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/** 只接受预览产生的完整差异。确认时还须用可信路径重新比较，不能仅信任调用方传入的状态。 */
public final class ImportPlan {
    private final Comparison preview;
    private final Map<String, OptionDiff> selected;
    private final Map<ModAdapter, OptionDiff> mods = new EnumMap<>(ModAdapter.class);
    private final AtomicBoolean consumed = new AtomicBoolean();

    public ImportPlan(Comparison preview, List<OptionDiff> selection) {
        if (preview.error() != null || preview.snapshot() == null || selection.isEmpty()) {
            throw new IllegalArgumentException("Missing preview or selection");
        }
        var changes = new HashMap<String, OptionDiff>();
        for (OptionDiff diff : selection) {
            int index = preview.differences().indexOf(diff);
            if (diff.status() != DiffStatus.CHANGED || index < 0) {
                throw new IllegalArgumentException("Invalid selection");
            }
            // Gson 的数字相等不代表原文字面量一致。只使用预览中的原始值。
            OptionDiff row = preview.differences().get(index);
            if (ProfileReader.VANILLA.contains(row.category())) {
                if (row.path().size() != 1 || changes.put(row.path().getFirst(), row) != null) {
                    throw new IllegalArgumentException("Invalid or duplicate vanilla selection");
                }
            } else {
                var adapter = ModAdapter.forCategory(row.category());
                if (!row.path().equals(adapter.path) || mods.put(adapter, row) != null
                        || !row.profileValue().toString().equals(diff.profileValue().toString())) {
                    throw new IllegalArgumentException("Invalid or duplicate mod selection");
                }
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
        return selected.size() + mods.size();
    }

    public List<String> targets() {
        var files = new ArrayList<String>();
        if (!selected.isEmpty()) {
            files.add(ImportService.OPTIONS);
        }
        mods.keySet().forEach(adapter -> files.add(adapter.file));
        return List.copyOf(files);
    }

    List<ImportTransaction.Change> changes() throws IOException {
        var result = new ArrayList<ImportTransaction.Change>();
        var snapshot = preview.snapshot();
        if (!selected.isEmpty()) {
            result.add(new ImportTransaction.Change(ImportService.OPTIONS, snapshot.original(), merge(), this::verify));
        }
        for (var adapter : mods.keySet()) {
            result.add(adapter.change(snapshot.modOriginals().get(adapter.category), mods.get(adapter), snapshot.environment()));
        }
        return result;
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
