package com.sparxilium.i18ntest.servermenu;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.plugin.Plugin;

/**
 * enum 範例：多語系伺服器選單。{@code /enum-menu} 開啟一個箱子介面（權限 {@code i18ntest.menu}），
 * 標題、按鈕名稱與說明都依開啟者的語言顯示。按鈕定義在 {@link MenuButton}，文本 key 在 {@link Msg}。
 */
public final class ServerMenu implements Listener {

    /** onEnable 呼叫一次：註冊本插件 jar 內 lang/servermenu/ 的所有 .yml，並檢查 {@link Msg} 每個 key 都有文本。 */
    public ServerMenu(Plugin plugin) {
        Msg.init(EssentialsI18NProvider.get().namespace("i18ntest-servermenu")
            .registerResources(plugin.getClass(), "lang/servermenu"));
    }

    /** {@code /enum-menu} */
    public LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("enum-menu")
            .requires(src -> src.getSender().hasPermission("i18ntest.menu"))
            .executes(ctx -> {
                if (!(ctx.getSource().getExecutor() instanceof Player player)) {
                    // console 沒有介面可開
                    Msg.PLAYERS_ONLY.send(ctx.getSource().getSender());
                    return 0;
                }
                open(player);
                return Command.SINGLE_SUCCESS;
            })
            .build();
    }

    /** 依玩家的語言建立選單並開啟。每次開啟都重新建立，所以玩家用 /lang 換語言後再開就是新語言。 */
    public void open(Player player) {
        Holder holder = new Holder();
        // 3 列 × 9 格；標題用玩家的語言
        Inventory inventory = Bukkit.createInventory(holder, 27, Msg.MENU_TITLE.component(player));
        holder.inventory = inventory;
        for (MenuButton button : MenuButton.values()) {
            inventory.setItem(button.slot, button.item(player));
        }
        player.openInventory(inventory);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        // 只處理本選單：用 InventoryHolder 辨識，不要用標題比對（標題每種語言都不同）
        if (!(event.getInventory().getHolder() instanceof Holder)) {
            return;
        }
        // 不讓玩家把物品拿出來
        event.setCancelled(true);
        // 只理會點在選單（上方）裡的格子，點自己背包不處理
        if (event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        MenuButton button = MenuButton.at(event.getSlot());
        if (button != null && event.getWhoClicked() instanceof Player player) {
            button.click(player);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    /** 標記「這是我們的選單」。 */
    private static final class Holder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
