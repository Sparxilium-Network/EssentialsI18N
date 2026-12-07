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
        /** Menu title. / 選單標題。 */
        TITLE("title"),
        /** Spawn button name. / 出生點按鈕名稱。 */
        SPAWN_NAME("button.spawn.name"),
        /** Spawn button description. / 出生點按鈕說明。 */
        SPAWN_LORE("button.spawn.lore"),
        /** Heal button name. / 治療按鈕名稱。 */
        HEAL_NAME("button.heal.name"),
        /** Heal button description. / 治療按鈕說明。 */
        HEAL_LORE("button.heal.lore"),
        /** Ping button name. / 延遲按鈕名稱。 */
        PING_NAME("button.ping.name"),
        /**
         * Ping button description: "Current: {0} ms"
         * <br>延遲按鈕說明：「目前：{0} 毫秒」
         * <br>{0} = current latency / 目前延遲
         */
        PING_LORE("button.ping.lore"),
        /** Language button name. / 語言按鈕名稱。 */
        LANGUAGE_NAME("button.language.name"),
        /**
         * Language button description: "Current: {0}"
         * <br>語言按鈕說明：「目前：{0}」
         * <br>{0} = current language / 目前語言
         */
        LANGUAGE_LORE("button.language.lore"),
        /** Close button name. / 關閉按鈕名稱。 */
        CLOSE_NAME("button.close.name"),
        /** Close button description. / 關閉按鈕說明。 */
        CLOSE_LORE("button.close.lore"),
        /** After teleporting to spawn. / 傳送到出生點後。 */
        TELEPORTED("feedback.teleported"),
        /** After healing. / 治療後。 */
        HEALED("feedback.healed"),
        /**
         * "Your ping is {0} ms."
         * <br>「你目前的延遲是 {0} 毫秒。」
         * <br>{0} = current latency / 目前延遲
         */
        YOUR_PING("feedback.ping"),
        /**
         * "Your language is {0}. Use /lang to change it."
         * <br>「你目前的語言是 {0}，可用 /lang 更改。」
         * <br>{0} = current language / 目前語言
         */
        YOUR_LANGUAGE("feedback.language"),
        /** Console tried to open the menu. / console 嘗試開啟選單。 */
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
         *
         * @param m texts of this command's namespace / 這個指令 namespace 的文本
         * @throws IllegalStateException if a key is missing / 缺 key 時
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
         *
         * @param who the player or console / 玩家或 console
         * @return a locale such as {@code zh_tw} / 語言代碼，例如 {@code zh_tw}
         */
        static String localeOf(Audience who) {
            return messages.i18n().localeOf(who);
        }

        /**
         * Converts this text into the receiver's language and sends it.
         * <br>把這段文本轉成接收者的語言並送出。
         *
         * @param to   receiver; its language is used / 接收者，用他的語言
         * @param args values for {0}, {1}… in order / 依序代入 {0}、{1}… 的值
         */
        void send(Audience to, Object... args) {
            messages.send(to, key, args);
        }

        /**
         * Only converts, does not send: for item names, menu titles or a per-viewer loop.
         * <br>只轉換、不送出：用在物品名稱、選單標題，或逐一發給每個人的迴圈。
         *
         * @param to   whose language to use / 用誰的語言
         * @param args values for {0}, {1}… in order / 依序代入 {0}、{1}… 的值
         * @return the converted text / 轉換後的文字
         */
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

        /**
         * Each constant passes its slot, icon and two texts here.
         * <br>每個常數在這裡傳入位置、圖示與兩段文本。
         *
         * @param slot position in the chest, 0–26 / 在箱子裡的位置，0–26
         * @param icon item shown / 顯示的物品
         * @param name text for the item name / 物品名稱的文本
         * @param lore text for the description / 說明文字的文本
         */
        Button(int slot, Material icon, Msg name, Msg lore) {
            this.slot = slot;
            this.icon = icon;
            this.name = name;
            this.lore = lore;
        }

        /**
         * What happens on click; each constant implements it.
         * <br>點擊時做什麼：每個常數各自實作。
         *
         * @param p who clicked / 點擊的玩家
         */
        abstract void click(Player p);

        /**
         * Values for {0}, {1}… in the description; none by default, buttons that need them override this.
         * <br>說明文字的 {0}、{1}…；預設沒有參數，需要的按鈕自己覆寫。
         *
         * @param p who opened the menu / 開啟選單的玩家
         * @return values in order / 依序的值
         */
        Object[] loreArgs(Player p) {
            return new Object[0];
        }
    }

    /**
     * Called once from onEnable: registers every .yml in lang/enum-menu/ and checks each Msg key.
     * <br>onEnable 呼叫一次：讀 lang/enum-menu/ 的所有 .yml，並檢查 Msg 的每個 key。
     *
     * @param plugin this plugin, used to load the language files from its jar / 本插件，用來從 jar 讀語言檔
     */
    public EnumMenu(Plugin plugin) {
        Msg.init(EssentialsI18NProvider.get().namespace("enum-menu")
            .registerResources(plugin.getClass(), "lang/enum-menu"));
    }

    /**
     * Builds the {@code /enum-menu} command; registered in the COMMANDS lifecycle event.
     * <br>建立 {@code /enum-menu} 指令；在 COMMANDS 生命週期事件裡註冊。
     *
     * @return the command node / 指令節點
     */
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
     *
     * @param player who opens it / 開啟的玩家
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
