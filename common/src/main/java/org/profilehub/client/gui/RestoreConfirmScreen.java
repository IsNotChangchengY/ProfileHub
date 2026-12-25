package org.profilehub.client.gui;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import org.profilehub.client.ProfileHubClient;
import org.profilehub.importer.ImportResult;
import org.profilehub.importer.ImportService;
import org.profilehub.importer.LastImport;

/** 冲突时必须单独确认覆盖。返回和 Esc 一律回到菜单，重新打开才生成新计划。 */
final class RestoreConfirmScreen extends PreviewTextScreen {
    private final LastImport last;
    private final boolean overwrite;
    private Button cancel;
    private Button confirm;
    private int delay;

    RestoreConfirmScreen(Screen menu, LastImport last, boolean overwrite) {
        super(menu, overwrite ? "确认丢弃导入后的修改？" : "撤销上次导入？",
                "先备份涉及的文件。原版恢复整份选项，模组只还原导入的字段。"
                        + "\n成功后游戏将立即退出，请从启动器重新启动。\n\n" + last.summary());
        this.last = last;
        this.overwrite = overwrite;
        delay = overwrite ? 20 : 0;
    }

    @Override
    protected void addButtons() {
        cancel = button("取消", width / 2 - 102, height - 26, 100, this::onClose);
        if (last.plan().conflict() && !overwrite) {
            button("继续核对…", width / 2 + 2, height - 26, 100,
                    () -> minecraft.setScreen(new RestoreConfirmScreen(parent, last, true)));
        } else {
            confirm = button(overwrite ? "覆盖并退出" : "撤销并退出", width / 2 + 2, height - 26, 100, this::restoreAndExit);
            confirm.active = delay == 0;
        }
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(cancel);
    }

    @Override
    public void tick() {
        super.tick();
        if (delay > 0 && --delay == 0) {
            confirm.active = true;
        }
    }

    private void restoreAndExit() {
        ImportResult result = ImportService.restore(ProfileHubClient.profiles(), last.plan(), overwrite,
                ClientCapabilities.capture(minecraft));
        if (result.successful()) {
            minecraft.stop();
            return;
        }
        String title = switch (result.status()) {
            case ROLLED_BACK -> "撤销失败，已回滚至撤销前";
            case INCOMPLETE -> "恢复不完整，请检查文件";
            default -> "未撤销，请重新核对";
        };
        var detail = new StringBuilder(result.detail());
        result.files().forEach((name, state) -> detail.append("\n").append(name).append("：").append(switch (state) {
            case ORIGINAL -> "未替换";
            case RESTORED -> "已恢复到撤销前";
            case CONFLICT -> "有外部修改，未覆盖";
            case FAILED, REPLACED -> "未能确认恢复";
        }));
        if (result.backup() != null) {
            detail.append("\n撤销备份目录：").append(result.backup());
        }
        if (result.status() == ImportResult.Status.INCOMPLETE) {
            detail.append("\n请先退出游戏，另存当前文件，核对清单与撤销前的备份。"
                    + "冲突时保留后续修改，按相对路径恢复。返回「上次结果」可重新检查。");
        } else {
            detail.append("\n返回后可重新检查上次结果并重试。");
        }
        minecraft.setScreen(new PreviewTextScreen(parent, title, detail.toString()));
    }
}
