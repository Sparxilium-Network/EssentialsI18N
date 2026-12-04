package com.sparxilium.essentialsi18n.common;

import com.sparxilium.essentialsi18n.api.EssentialsI18NProvider;
import com.sparxilium.essentialsi18n.common.PluginConfig.StorageConfig;
import com.sparxilium.essentialsi18n.common.storage.I18nStorage;
import com.sparxilium.essentialsi18n.common.storage.SqlStorage;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;
import org.slf4j.Logger;

/** 兩個平台共用的啟動流程：讀設定 → 開啟儲存 → 載入快取 → 註冊內建文本 → 公開 API。 */
public final class Bootstrap {
    private Bootstrap() {
    }

    public static I18nService start(Path dataDir, Logger logger, Function<UUID, Locale> clientLocale) throws Exception {
        PluginConfig config = PluginConfig.load(dataDir, logger);
        StorageConfig sc = config.storage();
        I18nStorage storage = null;
        try {
            storage = switch (sc.type()) {
                case SQLITE -> SqlStorage.sqlite(dataDir.resolve("data.db"), sc.tablePrefix(), logger);
                case MYSQL -> SqlStorage.mysql(sc.mysql(), sc.tablePrefix(), logger);
            };
        } catch (Exception e) {
            logger.error("Could not open {} storage; running in memory-only mode. "
                + "Language choices and custom texts will NOT be saved.", sc.type(), e);
        }
        if (storage != null) {
            logger.info("Default texts registered by plugins are {}stored in the database (storage.store-default-texts)",
                sc.storeDefaultTexts() ? "" : "not ");
        }
        I18nService service = new I18nService(logger, config.defaultLocale(), storage, sc.storeDefaultTexts(), clientLocale);
        service.load();
        BuiltinTexts.register(service);
        EssentialsI18NProvider.register(service);
        return service;
    }

    public static void stop(I18nService service) {
        if (service != null) {
            EssentialsI18NProvider.unregister(service);
            service.close();
        }
    }
}
