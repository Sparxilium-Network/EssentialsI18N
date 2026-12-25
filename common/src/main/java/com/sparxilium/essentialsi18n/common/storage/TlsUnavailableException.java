package com.sparxilium.essentialsi18n.common.storage;

import java.io.IOException;
import java.security.cert.CertificateException;
import java.sql.SQLException;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLPeerUnverifiedException;

/**
 * The database was reached, but it cannot provide the encryption that {@code storage.mysql.ssl-mode} asks for.
 * Retrying does not help, so the plugin must not start. A database that is merely unreachable is not this case.
 * <br>連得到資料庫，但它無法提供 {@code storage.mysql.ssl-mode} 要求的加密。重試沒有用，所以插件不可啟動。
 * 資料庫只是連不上時不屬於這種情況。
 */
public final class TlsUnavailableException extends SQLException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception with a message that tells the administrator what to do.
     * <br>建立例外，訊息會告訴管理員該怎麼做。
     *
     * @param sslMode the configured ssl-mode / 設定的 ssl-mode
     * @param cause   the connection failure / 連線失敗的原因
     */
    TlsUnavailableException(String sslMode, Throwable cause) {
        super("The database cannot provide the encrypted connection required by storage.mysql.ssl-mode: " + sslMode
            + " (" + rootMessage(cause) + "). Enable TLS or fix the certificate on the database, "
            + "or set ssl-mode to disable to connect WITHOUT encryption.", cause);
    }

    /**
     * Whether a connection failure proves that the database cannot provide the requested encryption. Timeouts, refused
     * or dropped connections and wrong passwords return false.
     * <br>連線失敗是否證明資料庫無法提供要求的加密。逾時、拒絕連線、中途斷線、密碼錯誤都回傳 false。
     *
     * @param failure the connection failure / 連線失敗的原因
     * @return true when retrying cannot help / 重試也沒有用時為 true
     */
    static boolean matches(Throwable failure) {
        for (Throwable t = failure; t != null; t = t.getCause()) {
            if (t instanceof CertificateException || t instanceof SSLPeerUnverifiedException) {
                return true;
            }
            // A connection dropped during the handshake is also an SSLHandshakeException, but caused by a plain IOException
            // 交握途中斷線也是 SSLHandshakeException，但原因是一般的 IOException
            if (t instanceof SSLHandshakeException
                && !(t.getCause() instanceof IOException io && !(io instanceof SSLException))) {
                return true;
            }
            // The driver has no error code for these two; check the wording again when upgrading MariaDB Connector/J
            // driver 沒有為這兩種情況提供錯誤碼；升級 MariaDB Connector/J 時要重新確認訊息文字
            String message = t.getMessage();
            if (t instanceof SQLException && message != null
                && (message.contains("ssl not enabled in the server") || message.contains("Self signed certificates"))) {
                return true;
            }
        }
        return false;
    }

    /**
     * The message of the innermost cause.
     * <br>最內層原因的訊息。
     *
     * @param failure the failure / 失敗原因
     * @return the message / 訊息
     */
    private static String rootMessage(Throwable failure) {
        Throwable t = failure;
        while (t.getCause() != null) {
            t = t.getCause();
        }
        return t.getMessage();
    }
}
