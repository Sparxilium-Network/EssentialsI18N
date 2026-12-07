package com.sparxilium.i18ntest.servermenu;

import java.util.List;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * 選單裡的每個按鈕：位置、圖示、名稱與說明的 key、點擊後做什麼。
 * 新增按鈕只要在這裡加一個常數，並在語言檔加上對應文本。
 */
public enum MenuButton {
    SPAWN(10, Material.COMPASS, Msg.SPAWN_NAME, Msg.SPAWN_LORE) {
        @Override
        void click(Player player) {
            player.closeInventory();
            // Folia：傳送一定要用 teleportAsync；完成後才回覆
            player.teleportAsync(player.getWorld().getSpawnLocation())
                .thenAccept(ok -> {
                    if (ok) {
                        Msg.TELEPORTED.send(player);
                    }
                });
        }
    },
    HEAL(12, Material.GOLDEN_APPLE, Msg.HEAL_NAME, Msg.HEAL_LORE) {
        @Override
        void click(Player player) {
            // 點擊事件在玩家所在區域的執行緒觸發，可以直接修改玩家狀態
            var maxHealth = player.getAttribute(Attribute.MAX_HEALTH);
            player.setHealth(maxHealth != null ? maxHealth.getValue() : 20);
            player.setFoodLevel(20);
            player.setSaturation(20);
            player.setFireTicks(0);
            Msg.HEALED.send(player);
        }
    },
    LANGUAGE(14, Material.BOOK, Msg.LANGUAGE_NAME, Msg.LANGUAGE_LORE) {
        @Override
        Object[] loreArgs(Player player) {
            // 說明文字裡的 {0}：玩家目前的語言
            return new Object[] {Msg.localeOf(player)};
        }

        @Override
        void click(Player player) {
            player.closeInventory();
            Msg.YOUR_LANGUAGE.send(player, Msg.localeOf(player));
        }
    },
    CLOSE(16, Material.BARRIER, Msg.CLOSE_NAME, Msg.CLOSE_LORE) {
        @Override
        void click(Player player) {
            player.closeInventory();
        }
    };

    final int slot;
    private final Material icon;
    private final Msg name;
    private final Msg lore;

    MenuButton(int slot, Material icon, Msg name, Msg lore) {
        this.slot = slot;
        this.icon = icon;
        this.name = name;
        this.lore = lore;
    }

    /** 點擊時執行；每個常數各自實作（上面 { ... } 裡的內容）。 */
    abstract void click(Player player);

    /** 說明文字的參數；預設沒有，需要的按鈕自己覆寫。 */
    Object[] loreArgs(Player player) {
        return new Object[0];
    }

    /** 依 viewer 的語言做出這個按鈕的物品：同一個選單，中文玩家看到中文、英文玩家看到英文。 */
    ItemStack item(Player viewer) {
        ItemStack item = ItemStack.of(icon);
        item.editMeta(meta -> {
            // 物品名稱與說明預設是斜體，關掉比較好讀
            meta.displayName(name.component(viewer).decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(lore.component(viewer, loreArgs(viewer)).decoration(TextDecoration.ITALIC, false)));
        });
        return item;
    }

    /** 依格子位置找按鈕；空格回傳 null。 */
    static MenuButton at(int slot) {
        for (MenuButton button : values()) {
            if (button.slot == slot) {
                return button;
            }
        }
        return null;
    }
}
