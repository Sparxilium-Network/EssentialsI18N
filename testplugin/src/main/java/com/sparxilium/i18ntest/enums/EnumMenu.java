package com.sparxilium.i18ntest.enums;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
import com.sparxilium.essentialsi18n.api.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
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
 * {@code /enum-menu} (enum style): opens a chest menu whose title, button names and descriptions follow the
 * opener's language.
 * <br>{@code /enum-menu}（enum 寫法）：開啟一個箱子選單，標題、按鈕名稱與說明都依開啟者的語言顯示。
 *
 * <ul>
 *   <li>Language files {@code lang/enum-menu/<locale>.yml}; namespace {@code enum-menu}; permission {@code i18ntest.enum.menu}.
 *       <br>語言檔 {@code lang/enum-menu/<語言>.yml}；namespace {@code enum-menu}；權限 {@code i18ntest.enum.menu}。</li>
 *   <li>Text keys are listed in {@link Msg}; buttons are the {@link Button} enum, each constant stating its slot,
 *       icon, texts and click action.
 *       <br>文本 key 列在 {@link Msg}；按鈕是 {@link Button} enum，每個常數寫明位置、圖示、文本與點擊動作。</li>
 *   <li>Arguments are positional, {@code {0}}.
 *       <br>參數用位置 {@code {0}}。</li>
 * </ul>
 * Compare: {@link com.sparxilium.i18ntest.json.JsonMenu} uses a record list for buttons and string-built keys.
 * <br>對照：{@link com.sparxilium.i18ntest.json.JsonMenu} 用 record 清單定義按鈕、用字串組 key。
 */
public final class EnumMenu implements Listener {

    /**
     * Every text this menu uses.
     * <br>這個選單用到的所有文本。
     */
    private enum Msg {
        TITLE("title"),
        SPAWN_NAME("button.spawn.name"),
        SPAWN_LORE("button.spawn.lore"),
        HEAL_NAME("button.heal.name"),
        HEAL_LORE("button.heal.lore"),
        PING_NAME("button.ping.name"),
        // {0} = current latency / 目前延遲
        PING_LORE("button.ping.lore"),
        LANGUAGE_NAME("button.language.name"),
        // {0} = current language / 目前語言
        LANGUAGE_LORE("button.language.lore"),
        CLOSE_NAME("button.close.name"),
        CLOSE_LORE("button.close.lore"),
        TELEPORTED("feedback.teleported"),
        HEALED("feedback.healed"),
        // {0} = current latency / 目前延遲
        YOUR_PING("feedback.ping"),
        // {0} = current language / 目前語言
        YOUR_LANGUAGE("feedback.language"),
        PLAYERS_ONLY("feedback.players-only");

        // Shared by all constants; volatile for Folia's region threads
        // 所有常數共用；volatile：Folia 的區域執行緒也要讀得到
        private static volatile Messages messages;
        private final String key;

        Msg(String key) {
            this.key = key;
        }

        /**
         * Throws if the default language lacks any key (caught at startup).
         * <br>預設語言缺任何一個 key 就拋出例外（開服時就會發現）。
         */
        static void init(Messages m) {
            for (Msg msg : values()) {
                if (m.raw(m.i18n().defaultLocale(), msg.key).isEmpty()) {
                    throw new IllegalStateException("Missing default text: " + m.namespace() + ":" + msg.key);
                }
            }
            messages = m;
        }

        /**
         * The language actually used for {@code who} (/lang choice → client language → server default).
         * <br>對方實際使用的語言（/lang 自選 → 客戶端語言 → 伺服器預設）。
         */
        static String localeOf(Audience who) {
            return messages.i18n().localeOf(who);
        }

        void send(Audience to, Object... args) {
            messages.send(to, key, args);
        }

        Component component(Audience to, Object... args) {
            return messages.component(to, key, args);
        }
    }

    /**
     * The buttons in the menu. To add one: add a constant, then its name and description to Msg and the language files.
     * <br>選單上的按鈕。新增按鈕：加一個常數，並在 Msg 與語言檔補上名稱、說明。
     */
    private enum Button {
        SPAWN(10, Material.COMPASS, Msg.SPAWN_NAME, Msg.SPAWN_LORE) {
            @Override
            void click(Player p) {
                p.closeInventory();
                // Folia: teleports must use teleportAsync; reply once it is done
                // Folia：傳送一定要用 teleportAsync；完成後才回覆
                p.teleportAsync(p.getWorld().getSpawnLocation())
                    .thenAccept(ok -> {
                        if (ok) {
                            Msg.TELEPORTED.send(p);
                        }
                    });
            }
        },
        HEAL(12, Material.GOLDEN_APPLE, Msg.HEAL_NAME, Msg.HEAL_LORE) {
            @Override
            void click(Player p) {
                // Click events fire on the player's region thread, so the player can be changed directly
                // 點擊事件在玩家所在區域的執行緒觸發，可以直接修改玩家狀態
                var maxHealth = p.getAttribute(Attribute.MAX_HEALTH);
                p.setHealth(maxHealth != null ? maxHealth.getValue() : 20);
                p.setFoodLevel(20);
                Msg.HEALED.send(p);
            }
        },
        PING(14, Material.CLOCK, Msg.PING_NAME, Msg.PING_LORE) {
            @Override
            Object[] loreArgs(Player p) {
                return new Object[] {p.getPing()};
            }

            @Override
            void click(Player p) {
                p.closeInventory();
                Msg.YOUR_PING.send(p, p.getPing());
            }
        },
        LANGUAGE(16, Material.BOOK, Msg.LANGUAGE_NAME, Msg.LANGUAGE_LORE) {
            @Override
            Object[] loreArgs(Player p) {
                return new Object[] {Msg.localeOf(p)};
            }

            @Override
            void click(Player p) {
                p.closeInventory();
                Msg.YOUR_LANGUAGE.send(p, Msg.localeOf(p));
            }
        },
        CLOSE(22, Material.BARRIER, Msg.CLOSE_NAME, Msg.CLOSE_LORE) {
            @Override
            void click(Player p) {
                p.closeInventory();
            }
        };

        final int slot;
        final Material icon;
        final Msg name;
        final Msg lore;

        Button(int slot, Material icon, Msg name, Msg lore) {
            this.slot = slot;
            this.icon = icon;
            this.name = name;
            this.lore = lore;
        }

        /**
         * What happens on click; each constant implements it.
         * <br>點擊時做什麼：每個常數各自實作。
         */
        abstract void click(Player p);

        /**
         * Values for {0}, {1}… in the description; none by default, buttons that need them override this.
         * <br>說明文字的 {0}、{1}…；預設沒有參數，需要的按鈕自己覆寫。
         */
        Object[] loreArgs(Player p) {
            return new Object[0];
        }
    }

    /**
     * Called once from onEnable: registers every .yml in lang/enum-menu/ and checks each Msg key.
     * <br>onEnable 呼叫一次：讀 lang/enum-menu/ 的所有 .yml，並檢查 Msg 的每個 key。
     */
    public EnumMenu(Plugin plugin) {
        Msg.init(EssentialsI18NProvider.get().namespace("enum-menu")
            .registerResources(plugin.getClass(), "lang/enum-menu"));
    }

    public LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("enum-menu")
            .requires(src -> src.getSender().hasPermission("i18ntest.enum.menu"))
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
     * Rebuilt on every open in the player's current language.
     * <br>每次開啟都依玩家目前的語言重新建立。
     */
    private void open(Player player) {
        Holder holder = new Holder();
        Inventory inventory = Bukkit.createInventory(holder, 27, Msg.TITLE.component(player));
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

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        // Recognise this menu by its InventoryHolder, not by its title (the title differs per language)
        // 用 InventoryHolder 辨識本選單；不要比對標題（每種語言的標題不同）
        if (!(event.getInventory().getHolder() instanceof Holder)) {
            return;
        }
        // Items cannot be taken out
        // 物品不能被拿走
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
