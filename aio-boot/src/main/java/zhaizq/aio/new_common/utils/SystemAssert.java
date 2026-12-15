package zhaizq.aio.new_common.utils;

import java.util.Collection;

/** CRM 业务参数断言工具。 */
public final class SystemAssert {

    /** 阻止实例化工具类。 */
    private SystemAssert() {
    }

    public static void isTrue(Boolean condition, String message) {
        if (condition == null || !condition) {
            throw new IllegalArgumentException(message);
        }
    }

    public static void isTrue(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }

    public static void isNotNull(Object str, String message) {
        if (str == null) {
            throw new IllegalArgumentException(message);
        }
    }

    public static void isNotEmpty(String str, String message) {
        if (str == null || str.isEmpty()) {
            throw new IllegalArgumentException(message);
        }
    }

    public static void isNotEmpty(Collection<?> str, String message) {
        if (str == null || str.isEmpty()) {
            throw new IllegalArgumentException(message);
        }
    }

    public static void isNotBlank(String str, String message) {
        if (str == null || str.isBlank()) {
            throw new IllegalArgumentException(message);
        }
    }
}
