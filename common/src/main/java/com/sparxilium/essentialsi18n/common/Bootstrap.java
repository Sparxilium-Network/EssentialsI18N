package com.sparxilium.essentialsi18n.common;

import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
import com.sparxilium.essentialsi18n.common.PluginConfig.StorageConfig;
import com.sparxilium.essentialsi18n.common.storage.I18nStorage;
import com.sparxilium.essentialsi18n.common.storage.SqlStorage;
import com.sparxilium.essentialsi18n.common.storage.TlsUnavailableException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;
import org.slf4j.Logger;

/**
 * Startup shared by both platforms: read config → open storage → load cache → register built-in texts → publish the API.
 * <br>兩個平台共用的啟動流程：讀設定 → 開啟儲存 → 載入快取 → 註冊內建文本 → 公開 API。
 */
public final class Bootstrap {
    private Bootstrap() {
    }

    /**
     * Starts the service and publishes it through {@link EssentialsI18NProvider}. If the storage cannot be opened,
     * the service still runs in memory-only mode (logged as an error) so other plugins keep working.
     * <br>啟動服務並透過 {@link EssentialsI18NProvider} 公開。儲存開不起來時仍以 memory-only 模式運作（記錄錯誤），
     * 讓其他插件照常使用。
     *
     * @param dataDir      the plugin data folder (config.yml, data.db) / 插件資料夾（config.yml、data.db）
     * @param logger       the platform logger / 平台的 logger
     * @param clientLocale returns an online player's client language, or null when offline
     *                     / 回傳線上玩家的客戶端語言；不在線時回傳 null
     * @return the running service / 運作中的服務
     * @throws TlsUnavailableException when the database cannot provide the requested encryption; the plugin must not start
     *                                 / 資料庫無法提供要求的加密；插件不可啟動
     * @throws Exception when config.yml cannot be read or is invalid / config.yml 無法讀取或內容錯誤
     */
    public static I18nService start(Path dataDir, Logger logger, Function<UUID, Locale> clientLocale) throws Exception {
        PluginConfig config = PluginConfig.load(dataDir, logger);
        StorageConfig sc = config.storage();
        // null = memory-only: nothing is saved, but lookups still work
        // null = memory-only：不儲存任何東西，但查詢照常可用
        I18nStorage storage = null;
        try {
            storage = switch (sc.type()) {
                case SQLITE -> SqlStorage.sqlite(dataDir.resolve("data.db"), sc.tablePrefix(), logger);
                case MYSQL -> SqlStorage.mysql(sc.mysql(), sc.tablePrefix(), logger);
            };
        } catch (TlsUnavailableException e) {
            // Certain and permanent: do not start. An unreachable database below keeps the plugin running instead.
            // 確定而且不會自己恢復：不啟動。下面的「連不上」則讓插件繼續運作。
            logger.error("EssentialsI18N is disabled. {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            logger.error("Could not open {} storage; running in memory-only mode. "
                + "Language choices and custom texts will NOT be saved.", sc.type(), e);
        }
        if (storage != null) {
            logger.info("Default texts registered by plugins are {}stored in the database (storage.store-default-texts)",
                sc.storeDefaultTexts() ? "" : "not ");
        }
        I18nService service = new I18nService(logger, config.defaultLocale(), storage, sc.storeDefaultTexts(), clientLocale);
        // Load texts and player languages into memory once; later lookups never touch the database
        // 一次把文本與玩家語言載入記憶體；之後的查詢都不碰資料庫
        service.load();
        BuiltinTexts.register(service);
        EssentialsI18NProvider.register(service);
        return service;
    }

    /**
     * Unpublishes the API and closes the service (waits up to 10 seconds for pending writes).
     * <br>取消公開 API 並關閉服務（最多等 10 秒寫完尚未完成的寫入）。
     *
     * @param service the service from {@link #start}; null (start failed) is ignored / {@link #start} 回傳的服務；null（啟動失敗）時略過
     */
    public static void stop(I18nService service) {
        if (service != null) {
            EssentialsI18NProvider.unregister(service);
            service.close();
        }
    }
}
