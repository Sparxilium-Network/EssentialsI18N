package com.sparxilium.i18ntest.json;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sparxilium.essentialsi18n.api.Arg;
import com.sparxilium.essentialsi18n.api.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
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
 * {@code /json-menu}: a chest menu whose title, button names and descriptions follow the opener's language.
 * The heal and ping buttons reuse {@link Actions} and the texts of /json-heal and /json-ping.
 * <br>{@code /json-menu}：箱子選單，標題、按鈕名稱與說明依開啟者的語言顯示。
 * 治療與延遲按鈕重用 {@link Actions} 以及 /json-heal、/json-ping 的文本。
 */
final class MenuCommand implements Listener {
    private final Messages msg;
    private final List<Button> buttons;

    /**
     * One button; its name and description keys are built from the id: {@code menu.<id>.name}, {@code menu.<id>.lore}.
     * <br>一個按鈕；名稱與說明的 key 由 id 組成：{@code menu.<id>.name}、{@code menu.<id>.lore}。
     *
     * @param slot     position in the chest, 0–26 / 在箱子裡的位置，0–26
     * @param icon     item shown / 顯示的物品
     * @param id       used to build keys / 組成 key 用
     * @param loreArgs named arguments for the description, computed per viewer / 說明文字的具名參數（依開啟者計算）
     * @param click    what happens on click / 點擊時做什麼
     */
    private record Button(int slot, Material icon, String id, Function<Player, Arg[]> loreArgs, Consumer<Player> click) {
    }

    /**
     * Creates the command and its buttons. / 建立指令與按鈕。
     *
     * @param msg the plugin's texts / 本插件的文本
     */
    MenuCommand(Messages msg) {
        this.msg = msg;
        this.buttons = List.of(
            new Button(10, Material.COMPASS, "spawn", p -> new Arg[0], p -> {
                p.closeInventory();
                // Folia: teleports must use teleportAsync; reply once it is done
                // Folia：傳送一定要用 teleportAsync；完成後才回覆
                p.teleportAsync(p.getWorld().getSpawnLocation()).thenAccept(ok -> {
                    if (ok) {
                        msg.send(p, "menu.teleported");
                    }
                });
            }),
            // Click events fire on the player's region thread, so Actions.heal can run directly.
            // Same code and same text as /json-heal.
            // 點擊事件在玩家所在區域的執行緒觸發，可以直接呼叫 Actions.heal；程式與文本都和 /json-heal 相同
            new Button(12, Material.GOLDEN_APPLE, "heal", p -> new Arg[0], p -> {
                Actions.heal(p);
                msg.send(p, "heal.self");
            }),
            // Same key choice and text as /json-ping
            // key 的選法與文本都和 /json-ping 相同
            new Button(14, Material.CLOCK, "ping", p -> new Arg[] {Arg.of("ping", p.getPing())}, p -> {
                p.closeInventory();
                msg.send(p, Actions.pingKey(p.getPing()), Arg.of("player", p.getName()), Arg.of("ping", p.getPing()));
            }),
            new Button(16, Material.BOOK, "language",
                p -> new Arg[] {Arg.of("locale", msg.i18n().localeOf(p))}, p -> {
                    p.closeInventory();
                    msg.send(p, "menu.your-language", Arg.of("locale", msg.i18n().localeOf(p)));
                }),
            new Button(22, Material.BARRIER, "close", p -> new Arg[0], Player::closeInventory));
    }

    /**
     * Builds the {@code /json-menu} command.
     * <br>建立 {@code /json-menu} 指令。
     *
     * @return the command node / 指令節點
     */
    LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("json-menu")
            .requires(src -> Permissions.allowed(src, Permissions.MENU))
            .executes(ctx -> {
                if (!(ctx.getSource().getSender() instanceof Player player)) {
                    msg.send(ctx.getSource().getSender(), "common.players-only");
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
        Inventory inventory = Bukkit.createInventory(holder, 27, msg.component(player, "menu.title"));
        holder.inventory = inventory;
        for (Button button : buttons) {
            ItemStack item = ItemStack.of(button.icon());
            item.editMeta(meta -> {
                // Item names and lore are italic by default; turning it off reads better
                // 物品名稱與說明預設是斜體，關掉比較好讀
                meta.displayName(msg.component(player, "menu." + button.id() + ".name")
                    .decoration(TextDecoration.ITALIC, false));
                meta.lore(List.of(msg.component(player, "menu." + button.id() + ".lore",
                        (Object[]) button.loreArgs().apply(player))
                    .decoration(TextDecoration.ITALIC, false)));
            });
            inventory.setItem(button.slot(), item);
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
        for (Button button : buttons) {
            if (button.slot() == event.getSlot()) {
                button.click().accept(player);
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
     * Marks an inventory as "this is the /json-menu menu".
     * <br>標記「這是 /json-menu 的選單」。
     */
    private static final class Holder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
