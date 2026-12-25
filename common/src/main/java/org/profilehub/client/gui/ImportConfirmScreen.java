package org.profilehub.client.gui;

import org.profilehub.client.ProfileHubClient;
import org.profilehub.importer.Comparison;
import org.profilehub.importer.ImportPlan;
import org.profilehub.importer.ImportResult;
import org.profilehub.importer.ImportService;
import org.profilehub.importer.OptionDiff;

import java.util.List;

final class ImportConfirmScreen extends PreviewTextScreen {
    private final ImportPreviewScreen preview;
    private final String name;
    private final ImportPlan plan;

    ImportConfirmScreen(ImportPreviewScreen preview, String name, Comparison comparison, List<OptionDiff> selected) {
        this(preview, name, new ImportPlan(comparison, selected), selected);
    }

    private ImportConfirmScreen(ImportPreviewScreen preview, String name, ImportPlan plan, List<OptionDiff> selected) {
        super(preview, "确认应用 " + selected.size() + " 项并退出？",
                "只修改本实例的以下文件：\n" + String.join("\n", plan.targets()) + "\n原件备份至本实例的 profilehub/backups/ 目录"
                        + "\n成功后游戏将立即退出，请从启动器重新启动。\n\n" + PreviewText.review(selected));
        this.preview = preview;
        this.name = name;
        this.plan = plan;
    }

    @Override
    protected void addButtons() {
        button("取消", width / 2 - 102, height - 26, 100, this::onClose);
        button("应用并退出", width / 2 + 2, height - 26, 100, this::applyAndExit);
    }

    private void applyAndExit() {
        ImportResult result = ImportService.apply(ProfileHubClient.profiles(), name, plan,
                ClientCapabilities.capture(minecraft));
        if (result.successful()) {
            minecraft.stop();
            return;
        }
        String title = switch (result.status()) {
            case ROLLED_BACK -> "导入失败，已回滚";
            case INCOMPLETE -> "恢复不完整，请检查文件";
            default -> "未写入，请重新核对";
        };
        String detail = result.detail();
        if (result.backup() != null) {
            detail += "\n备份目录：" + result.backup();
        }
        if (result.status() == ImportResult.Status.INCOMPLETE) {
            detail += "\n请退出游戏，另存当前文件，核对清单后按相对路径恢复原件。"
                    + "如有冲突，请先保留后续修改。重新打开配置可再次检查。";
        }
        minecraft.setScreen(new PreviewTextScreen(preview.refreshed(), title, detail));
    }
}
