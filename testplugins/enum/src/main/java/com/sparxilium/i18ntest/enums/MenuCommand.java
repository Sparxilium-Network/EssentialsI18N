package com.sparxilium.i18ntest.enums;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /enum-menu}: a chest menu whose title, button names and descriptions follow the opener's language.
 * The heal and ping buttons reuse {@link Actions} and the texts of /enum-heal and /enum-ping.
 * <br>{@code /enum-menu}：箱子選單，標題、按鈕名稱與說明依開啟者的語言顯示。
 * 治療與延遲按鈕重用 {@link Actions} 以及 /enum-heal、/enum-ping 的文本。
 */
final class MenuCommand implements Listener {

    /**
     * The buttons: each constant names its texts as {@link Msg} constants and implements its own click.
     * <br>按鈕：每個常數用 {@link Msg} 常數指定自己的文本，並各自實作點擊。
     */
    private enum Button {
        /** Teleport to spawn / 回到出生點 */
        SPAWN(10, Material.COMPASS, Msg.MENU_SPAWN_NAME, Msg.MENU_SPAWN_LORE) {
            @Override
            void click(Player p) {
                p.closeInventory();
                // Folia: teleports must use teleportAsync; reply once it is done
                // Folia：傳送一定要用 teleportAsync；完成後才回覆
                p.teleportAsync(p.getWorld().getSpawnLocation()).thenAccept(ok -> {
                    if (ok) {
                        Msg.MENU_TELEPORTED.send(p);
                    }
                });
            }
        },
        /** Heal: same code and text as /enum-heal / 治療：程式與文本都和 /enum-heal 相同 */
        HEAL(12, Material.GOLDEN_APPLE, Msg.MENU_HEAL_NAME, Msg.MENU_HEAL_LORE) {
            @Override
            void click(Player p) {
                // Click events fire on the player's region thread, so Actions.heal can run directly
                // 點擊事件在玩家所在區域的執行緒觸發，可以直接呼叫 Actions.heal
                Actions.heal(p);
                Msg.HEAL_SELF.send(p);
            }
        },
        /** Ping: same text choice as /enum-ping / 延遲：文本的選法和 /enum-ping 相同 */
        PING(14, Material.CLOCK, Msg.MENU_PING_NAME, Msg.MENU_PING_LORE) {
            @Override
            Object[] loreArgs(Player p) {
                return new Object[] {p.getPing()};
            }

            @Override
            void click(Player p) {
                p.closeInventory();
                Actions.pingText(p.getPing()).send(p, p.getName(), p.getPing());
            }
        },
        /** Show the language / 顯示語言 */
        LANGUAGE(16, Material.BOOK, Msg.MENU_LANGUAGE_NAME, Msg.MENU_LANGUAGE_LORE) {
            @Override
            Object[] loreArgs(Player p) {
                return new Object[] {Msg.localeOf(p)};
            }

            @Override
            void click(Player p) {
                p.closeInventory();
                Msg.MENU_YOUR_LANGUAGE.send(p, Msg.localeOf(p));
            }
        },
        /** Close the menu / 關閉選單 */
        CLOSE(22, Material.BARRIER, Msg.MENU_CLOSE_NAME, Msg.MENU_CLOSE_LORE) {
            @Override
            void click(Player p) {
                p.closeInventory();
            }
        };

        private final int slot;
        private final Material icon;
        private final Msg name;
        private final Msg lore;

        Button(int slot, Material icon, Msg name, Msg lore) {
            this.slot = slot;
            this.icon = icon;
            this.name = name;
            this.lore = lore;
        }

        /**
         * Values for the description's {0}, {1}…; none by default.
         * <br>說明文字 {0}、{1}… 的值；預設沒有。
         *
         * @param p who opens the menu / 開啟選單的玩家
         * @return the arguments / 參數
         */
        Object[] loreArgs(Player p) {
            return new Object[0];
        }

        /**
         * What happens on click. / 點擊時做什麼。
         *
         * @param p who clicked / 點擊的玩家
         */
        abstract void click(Player p);
    }

    /**
     * Creates the command. / 建立指令。
     */
    MenuCommand() {
    }

    /**
     * Builds the {@code /enum-menu} command.
     * <br>建立 {@code /enum-menu} 指令。
     *
     * @return the command node / 指令節點
     */
    LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("enum-menu")
            .requires(src -> Permissions.allowed(src, Permissions.MENU))
            .executes(ctx -> {
                if (!(ctx.getSource().getSender() instanceof Player player)) {
                    Msg.PLAYERS_ONLY.send(ctx.getSource().getSender());
                    return 0;
                }
                open(player);
                return Command.SINGLE_SUCCESS;
            })
            .build();
    }

    /**
     * Rebuilt on every open in the player's current language, so after /lang the next open uses the new language.
     * <br>每次開啟都依玩家目前的語言重新建立，所以用 /lang 換語言後再開就是新語言。
     *
     * @param player who opens it / 開啟的玩家
     */
    private void open(Player player) {
        Holder holder = new Holder();
        Inventory inventory = Bukkit.createInventory(holder, 27, Msg.MENU_TITLE.component(player));
        holder.inventory = inventory;
        for (Button button : Button.values()) {
            ItemStack item = ItemStack.of(button.icon);
            item.editMeta(meta -> {
                // Item names and lore are italic by default; turning it off reads better
                // 物品名稱與說明預設是斜體，關掉比較好讀
                meta.displayName(button.name.component(player).decoration(TextDecoration.ITALIC, false));
                meta.lore(List.of(button.lore.component(player, button.loreArgs(player))
                    .decoration(TextDecoration.ITALIC, false)));
            });
            inventory.setItem(button.slot, item);
        }
        player.openInventory(inventory);
    }

    /**
     * Runs the clicked button; blocks taking items.
     * <br>執行被點的按鈕；禁止拿走物品。
     *
     * @param event the click event / 點擊事件
     */
    @EventHandler
    public void onClick(InventoryClickEvent event) {
        // Recognise this menu by its InventoryHolder, not by its title (the title differs per language)
        // 用 InventoryHolder 辨識本選單；不要比對標題（每種語言的標題不同）
        if (!(event.getInventory().getHolder() instanceof Holder)) {
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() != event.getView().getTopInventory()
            || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        for (Button button : Button.values()) {
            if (button.slot == event.getSlot()) {
                button.click(player);
            }
        }
    }

    /**
     * Blocks dragging items into or out of the menu.
     * <br>禁止在選單裡拖曳物品。
     *
     * @param event the drag event / 拖曳事件
     */
    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    /**
     * Marks an inventory as "this is the /enum-menu menu".
     * <br>標記「這是 /enum-menu 的選單」。
     */
    private static final class Holder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
