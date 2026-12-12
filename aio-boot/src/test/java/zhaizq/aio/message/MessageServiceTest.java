package zhaizq.aio.message;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import zhaizq.aio.message.entity.MessageEntity;
import zhaizq.aio.message.entity.MessageTypeEnum;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;

import static org.junit.jupiter.api.Assertions.fail;

@SpringBootTest
class MessageServiceTest {
    @Autowired MessageService messageService;

    @Test
    void saveMessagesConcurrently() throws InterruptedException, ExecutionException {
        int concurrency = 100;
        int messageCount = 100_000;
        List<Long> userPool = ThreadLocalRandom.current().longs(1L, Long.MAX_VALUE)
                .distinct().limit(300).boxed().toList();
        long[] latencyNanos = new long[messageCount];
        LongAdder failures = new LongAdder();
        LongAdder deadlocks = new LongAdder();
        LongAdder deliveries = new LongAdder();
        AtomicReference<RuntimeException> firstFailure = new AtomicReference<>();
        CountDownLatch ready = new CountDownLatch(concurrency);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Void>> workers = new ArrayList<>(concurrency);
        ExecutorService executor = Executors.newFixedThreadPool(concurrency);
        long elapsedNanos;
        try {
            for (int worker = 0; worker < concurrency; worker++) {
                int firstIndex = worker;
                workers.add(executor.submit(() -> {
                    ThreadLocalRandom random = ThreadLocalRandom.current();
                    ready.countDown();
                    start.await();
                    for (int i = firstIndex; i < messageCount; i += concurrency) {
                        int recipientCount = random.nextInt(3, 6);
                        List<Long> recipients = random.ints(0, userPool.size())
                                .distinct().limit(recipientCount).mapToObj(userPool::get).toList();
                        MessageEntity message = new MessageEntity();
                        message.setType(MessageTypeEnum.Normal);
                        message.setInfo("{}");

                        RuntimeException failure = null;
                        long beforeSave = System.nanoTime();
                        try {
                            messageService.saveMessage(message, recipients);
                        } catch (RuntimeException ex) {
                            failure = ex;
                        }
                        latencyNanos[i] = System.nanoTime() - beforeSave;
                        if (failure == null) {
                            deliveries.add(recipients.size());
                        } else {
                            failures.increment();
                            firstFailure.compareAndSet(null, failure);
                            if (isMysqlDeadlock(failure)) {
                                deadlocks.increment();
                            }
                        }
                    }
                    return null;
                }));
            }
            ready.await();
            long started = System.nanoTime();
            start.countDown();
            for (Future<Void> worker : workers) {
                worker.get();
            }
            elapsedNanos = System.nanoTime() - started;
        } finally {
            executor.shutdownNow();
        }

        double seconds = elapsedNanos / 1_000_000_000.0;
        long succeeded = messageCount - failures.sum();
        Arrays.sort(latencyNanos);
        System.out.printf("用户=%d 并发=%d 尝试=%d 成功=%d 失败=%d 其中死锁=%d 成功投递人次=%d%n",
                userPool.size(), concurrency, messageCount, succeeded, failures.sum(), deadlocks.sum(), deliveries.sum());
        System.out.printf("总耗时=%.3f s 成功吞吐=%.2f 条/s 投递吞吐=%.2f 人次/s%n",
                seconds, succeeded / seconds, deliveries.sum() / seconds);
        System.out.printf("saveMessage 延迟（全部尝试，ms）平均=%.2f P50=%.2f P95=%.2f P99=%.2f 最大=%.2f%n",
                Arrays.stream(latencyNanos).average().orElseThrow() / 1_000_000.0,
                percentileMillis(latencyNanos, 50), percentileMillis(latencyNanos, 95),
                percentileMillis(latencyNanos, 99), latencyNanos[messageCount - 1] / 1_000_000.0);
        if (firstFailure.get() != null) {
            fail("保存失败 " + failures.sum() + " 条，首个异常见下方", firstFailure.get());
        }
    }

    private static double percentileMillis(long[] sortedNanos, int percentile) {
        int rank = (int) Math.ceil(sortedNanos.length * percentile / 100.0);
        return sortedNanos[rank - 1] / 1_000_000.0;
    }

    private static boolean isMysqlDeadlock(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && sql.getErrorCode() == 1213) {
                return true;
            }
        }
        return false;
    }

    @Test
    void action2() {
        long time = System.currentTimeMillis();
        messageService.userRead(Long.MAX_VALUE, 2130923306604421122L);
        System.out.println(System.currentTimeMillis() - time);

        time = System.currentTimeMillis();
        messageService.userReadAll(Long.MAX_VALUE, MessageTypeEnum.Normal);
        System.out.println(System.currentTimeMillis() - time);
    }

    @Test
    void action3() {

    }

    @Test
    void action4() {
        MessageEntity messageEntity = new MessageEntity();
        messageEntity.setType(MessageTypeEnum.Normal);
        messageEntity.setInfo("{}");
        for (int i = 0; i < 100; i++) {
            messageEntity.setId(null);
            long time = System.currentTimeMillis();
            messageService.saveMessage(messageEntity, List.of(Long.MAX_VALUE));
            System.out.println(System.currentTimeMillis() - time);
        }
    }

    public static void main(String[] args) {
        System.out.println(Long.MAX_VALUE);
    }
}
