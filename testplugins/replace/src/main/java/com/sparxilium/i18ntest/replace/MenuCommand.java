package com.sparxilium.i18ntest.replace;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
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
 * {@code /replace-menu}: a chest menu whose title, button names and descriptions follow the opener's language.
 * Item names and lore need a Component, so the text goes through {@link Texts#parse}.
 * <br>{@code /replace-menu}：箱子選單，標題、按鈕名稱與說明依開啟者的語言顯示。
 * 物品名稱與說明要的是 Component，所以文字要經過 {@link Texts#parse}。
 */
final class MenuCommand implements Listener {
    private final Texts texts;
    private final List<Button> buttons;

    /**
     * One button; its name and description keys are built from the id: {@code menu.<id>.name}, {@code menu.<id>.lore}.
     * <br>一個按鈕；名稱與說明的 key 由 id 組成：{@code menu.<id>.name}、{@code menu.<id>.lore}。
     *
     * @param slot         position in the chest, 0–26 / 在箱子裡的位置，0–26
     * @param icon         item shown / 顯示的物品
     * @param id           used to build keys / 組成 key 用
     * @param placeholders placeholder → value for the description, computed per viewer / 說明文字的佔位符 → 值（依開啟者計算）
     * @param click        what happens on click / 點擊時做什麼
     */
    private record Button(int slot, Material icon, String id, Function<Player, Map<String, Object>> placeholders,
                          Consumer<Player> click) {
    }

    /**
     * Creates the command and its buttons. / 建立指令與按鈕。
     *
     * @param texts the plugin's texts / 本插件的文本
     */
    MenuCommand(Texts texts) {
        this.texts = texts;
        this.buttons = List.of(
            new Button(10, Material.COMPASS, "spawn", p -> Map.of(), p -> {
                p.closeInventory();
                // Folia: teleports must use teleportAsync; reply once it is done
                // Folia：傳送一定要用 teleportAsync；完成後才回覆
                p.teleportAsync(p.getWorld().getSpawnLocation()).thenAccept(ok -> {
                    if (ok) {
                        p.sendRichMessage(texts.get(p, "menu.teleported"));
                    }
                });
            }),
            // Click events fire on the player's region thread, so Actions.heal can run directly.
            // Same code and same text as /replace-heal.
            // 點擊事件在玩家所在區域的執行緒觸發，可以直接呼叫 Actions.heal；程式與文本都和 /replace-heal 相同
            new Button(12, Material.GOLDEN_APPLE, "heal", p -> Map.of(), p -> {
                Actions.heal(p);
                p.sendRichMessage(texts.get(p, "heal.self"));
            }),
            // Same key choice and text as /replace-ping
            // key 的選法與文本都和 /replace-ping 相同
            new Button(14, Material.CLOCK, "ping", p -> Map.of("ping", p.getPing()), p -> {
                p.closeInventory();
                p.sendRichMessage(texts.get(p, Actions.pingKey(p.getPing())),
                    Texts.value("player_1", p.getName()),
                    Texts.value("ping", p.getPing()));
            }),
            new Button(16, Material.BOOK, "language", p -> Map.of("locale", texts.locale(p)), p -> {
                p.closeInventory();
                p.sendRichMessage(texts.get(p, "menu.your-language"),
                    Texts.value("locale", texts.locale(p)));
            }),
            new Button(22, Material.BARRIER, "close", p -> Map.of(), Player::closeInventory));
    }

    /**
     * Builds the {@code /replace-menu} command.
     * <br>建立 {@code /replace-menu} 指令。
     *
     * @return the command node / 指令節點
     */
    LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("replace-menu")
            .requires(src -> Permissions.allowed(src, Permissions.MENU))
            .executes(ctx -> {
                var sender = ctx.getSource().getSender();
                if (!(sender instanceof Player player)) {
                    sender.sendRichMessage(texts.get(sender, "common.players-only"));
                    return 0;
                }
                open(player);
                return Command.SINGLE_SUCCESS;
            })
            .build();
    }

    /**
     * Gets a text, replaces every placeholder of the map with its value, and turns it into a Component
     * without the default italics of item names.
     * <br>取得文字、把 map 裡每個佔位符換成對應的值，再轉成 Component，並去掉物品名稱預設的斜體。
     *
     * @param viewer       who will read it / 要看這段文字的人
     * @param key          the key / key
     * @param placeholders placeholder → value, e.g. "ping" → 42 / 佔位符 → 值，例如 "ping" → 42
     * @return the finished Component / 完成的 Component
     */
    private Component item(Player viewer, String key, Map<String, Object> placeholders) {
        TagResolver[] values = placeholders.entrySet().stream()
            .map(entry -> Texts.value(entry.getKey(), entry.getValue()))
            .toArray(TagResolver[]::new);
        return Texts.parse(texts.get(viewer, key), values).decoration(TextDecoration.ITALIC, false);
    }

    /**
     * Rebuilt on every open in the player's current language, so after /lang the next open uses the new language.
     * <br>每次開啟都依玩家目前的語言重新建立，所以用 /lang 換語言後再開就是新語言。
     *
     * @param player who opens it / 開啟的玩家
     */
    private void open(Player player) {
        Holder holder = new Holder();
        Inventory inventory = Bukkit.createInventory(holder, 27, Texts.parse(texts.get(player, "menu.title")));
        holder.inventory = inventory;
        for (Button button : buttons) {
            ItemStack item = ItemStack.of(button.icon());
            item.editMeta(meta -> {
                meta.displayName(item(player, "menu." + button.id() + ".name", Map.of()));
                meta.lore(List.of(item(player, "menu." + button.id() + ".lore", button.placeholders().apply(player))));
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
     * Marks an inventory as "this is the /replace-menu menu".
     * <br>標記「這是 /replace-menu 的選單」。
     */
    private static final class Holder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
