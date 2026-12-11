package zhaizq.aio.common.utils;

import lombok.extern.slf4j.Slf4j;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

@Slf4j
public class ZqUtil {
    /**
     * 逐个执行任务，捕获异常时记录警告并继续执行后续任务。
     */
    public static void runIgnoreEx(ThrowRunnable... function) {
        if (function == null)
            return;

        for (ThrowRunnable throwRunnable : function) {
            try {
                throwRunnable.run();
            } catch (Exception e) {
                log.warn("try error", e);
            }
        }
    }

    /**
     * 执行取值操作，捕获异常时记录警告并返回 null。
     */
    public static <T> T getIgnoreEx(ThrowSupplier<T> function) {
        try {
            return function.get();
        } catch (Exception e) {
            log.warn("try error", e);
            return null;
        }
    }

    /**
     * 条件为真时执行任务
     */
    public static void runIf(boolean condition, Runnable runnable) {
        if (condition) {
            runnable.run();
        }
    }

    /**
     * 条件为真时取值
     */
    public static <T> T getIf(boolean condition, Supplier<T> function) {
        return condition ? function.get() : null;
    }

    public static <T> T getIfNull(T data, Supplier<T> function) {
        return data != null ? data : function.get();
    }

    public static <T> T getIfNull(T data, T def) {
        return data != null ? data : def;
    }

    public static <T> void runIfNotNull(T data, Consumer<T> consumer) {
        if (data != null)
            consumer.accept(data);
    }

    public static <T, R> R getIfNotNull(T data, Function<T, R> function) {
        return data == null ? null : function.apply(data);
    }

    public interface ThrowRunnable {
        /**
         * 执行允许抛出异常的任务。
         */
        void run() throws Exception;
    }

    public interface ThrowSupplier<T> {
        /**
         * 执行允许抛出异常的取值操作。
         */
        T get() throws Exception;
    }
}
