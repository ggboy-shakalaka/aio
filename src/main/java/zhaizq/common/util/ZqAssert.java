package zhaizq.common.util;

import java.util.Collection;

/** CRM 业务参数断言工具。 */
public final class ZqAssert {

    /** 阻止实例化工具类。 */
    private ZqAssert() {
    }

    public static void isTrue(boolean condition, String message) {
        if (!condition) {
            throw new RuntimeException(message);
        }
    }

    public static void isNotNull(Object str, String message) {
        if (str == null) {
            throw new RuntimeException(message);
        }
    }

    public static void isNotEmpty(String str, String message) {
        if (str == null || str.isEmpty()) {
            throw new RuntimeException(message);
        }
    }

    public static void isNotEmpty(Collection<?> str, String message) {
        if (str == null || str.isEmpty()) {
            throw new RuntimeException(message);
        }
    }

    public static void isNotBlank(String str, String message) {
        if (str == null || str.isBlank()) {
            throw new RuntimeException(message);
        }
    }
}
