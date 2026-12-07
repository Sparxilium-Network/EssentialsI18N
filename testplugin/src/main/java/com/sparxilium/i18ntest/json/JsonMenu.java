package com.sparxilium.i18ntest.json;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sparxilium.essentialsi18n.api.Arg;
import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
import com.sparxilium.essentialsi18n.api.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/**
 * {@code /json-menu}（JSON 寫法）：開啟一個箱子選單，標題、按鈕名稱與說明都依開啟者的語言顯示。
 *
 * <ul>
 *   <li>語言檔：{@code lang/json-menu/<語言>.json}；namespace {@code json-menu}；權限 {@code i18ntest.json.menu}。</li>
 *   <li>按鈕用 {@link Button} record 列在 {@link #BUTTONS}，名稱與說明的 key 由按鈕 id 組成：
 *       {@code "button.<id>.name"}、{@code "button.<id>.lore"}。</li>
 *   <li>說明裡的參數是具名的 {@code {ping}}、{@code {locale}}。</li>
 * </ul>
 * 對照：{@link com.sparxilium.i18ntest.enums.EnumMenu} 用 enum 定義按鈕。
 */
public final class JsonMenu implements Listener {
    private final Messages msg;

    /**
     * 一個按鈕。
     *
     * @param id       組成 key 用，例如 "spawn" → button.spawn.name、button.spawn.lore
     * @param loreArgs 說明文字的具名參數（依開啟者計算）
     * @param click    點擊時做什麼
     */
    private record Button(int slot, Material icon, String id, Function<Player, Arg[]> loreArgs, Consumer<Player> click) {
    }

    private final List<Button> buttons;

    /** onEnable 呼叫一次：讀 lang/json-menu/ 的所有 .json。 */
    public JsonMenu(Plugin plugin) {
        this.msg = EssentialsI18NProvider.get().namespace("json-menu")
            .registerResources(plugin.getClass(), "lang/json-menu");
        this.buttons = List.of(
            new Button(10, Material.COMPASS, "spawn", p -> new Arg[0], p -> {
                p.closeInventory();
                // Folia：傳送一定要用 teleportAsync；完成後才回覆
                p.teleportAsync(p.getWorld().getSpawnLocation())
                    .thenAccept(ok -> {
                        if (ok) {
                            msg.send(p, "feedback.teleported");
                        }
                    });
            }),
            new Button(12, Material.GOLDEN_APPLE, "heal", p -> new Arg[0], p -> {
                // 點擊事件在玩家所在區域的執行緒觸發，可以直接修改玩家狀態
                var maxHealth = p.getAttribute(Attribute.MAX_HEALTH);
                p.setHealth(maxHealth != null ? maxHealth.getValue() : 20);
                p.setFoodLevel(20);
                msg.send(p, "feedback.healed");
            }),
            new Button(14, Material.CLOCK, "ping",
                p -> new Arg[] {Arg.of("ping", p.getPing())}, p -> {
                    p.closeInventory();
                    msg.send(p, "feedback.ping", Arg.of("ping", p.getPing()));
                }),
            new Button(16, Material.BOOK, "language",
                p -> new Arg[] {Arg.of("locale", msg.i18n().localeOf(p))}, p -> {
                    p.closeInventory();
                    msg.send(p, "feedback.language", Arg.of("locale", msg.i18n().localeOf(p)));
                }),
            new Button(22, Material.BARRIER, "close", p -> new Arg[0], Player::closeInventory));
    }

    public LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("json-menu")
            .requires(src -> src.getSender().hasPermission("i18ntest.json.menu"))
            .executes(ctx -> {
                if (!(ctx.getSource().getSender() instanceof Player player)) {
                    msg.send(ctx.getSource().getSender(), "feedback.players-only");
                    return 0;
                }
                open(player);
                return Command.SINGLE_SUCCESS;
            })
            .build();
    }

    /** 每次開啟都依玩家目前的語言重新建立，所以用 /lang 換語言後再開就是新語言。 */
    private void open(Player player) {
        Holder holder = new Holder();
        Inventory inventory = Bukkit.createInventory(holder, 27, msg.component(player, "title"));
        holder.inventory = inventory;
        for (Button button : buttons) {
            ItemStack item = ItemStack.of(button.icon());
            item.editMeta(meta -> {
                // 物品名稱與說明預設是斜體，關掉比較好讀
                meta.displayName(msg.component(player, "button." + button.id() + ".name")
                    .decoration(TextDecoration.ITALIC, false));
                meta.lore(List.of(msg.component(player, "button." + button.id() + ".lore",
                        (Object[]) button.loreArgs().apply(player))
                    .decoration(TextDecoration.ITALIC, false)));
            });
            inventory.setItem(button.slot(), item);
        }
        player.openInventory(inventory);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        // 用 InventoryHolder 辨識本選單；不要比對標題（每種語言的標題不同）
        if (!(event.getInventory().getHolder() instanceof Holder)) {
            return;
        }
        event.setCancelled(true); // 物品不能被拿走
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

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    /** 標記「這是 /json-menu 的選單」。 */
    private static final class Holder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
