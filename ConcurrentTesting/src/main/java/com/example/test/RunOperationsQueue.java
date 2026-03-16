package com.example.test;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;
import com.example.utils.QueueADT;

/**
 * Worker thread for Queue consistency and non-blocking tests.
 * Each thread repeatedly enqueues and dequeues values, tracking counts.
 *
 * Shared counters are passed in so the test harness can verify completeness:
 * totalEnqueued == totalDequeued + (items remaining in queue)
 */
public class RunOperationsQueue implements Runnable {

    private final QueueADT queue;
    private final int threadId;
    private final int keyRange;
    private final boolean testSanity;
    private final int[] results;
    private final AtomicInteger totalEnqueued;
    private final AtomicInteger totalDequeued;

    public RunOperationsQueue(
            QueueADT queue,
            int threadId,
            int keyRange,
            int[] results,
            AtomicInteger totalEnqueued,
            AtomicInteger totalDequeued,
            AtomicInteger unusedParam, // kept for API compat
            boolean testSanity) throws IOException {
        this.queue = queue;
        this.threadId = threadId;
        this.keyRange = keyRange;
        this.results = results;
        this.totalEnqueued = totalEnqueued;
        this.totalDequeued = totalDequeued;
        this.testSanity = testSanity;
    }

    private void sanityRun() {
        while (!RunController.startFlag)
            ;

        int ops = 0;
        while (!RunController.stopFlag) {
            int val = (int) (Math.random() * keyRange);

            // Alternate: enqueue then dequeue
            queue.enqueue(val);
            totalEnqueued.incrementAndGet();
            ops++;

            int got = queue.dequeue();
            if (got != -1) {
                totalDequeued.incrementAndGet();
                ops++;
            }
            RunController.globalOps.addAndGet(2);
        }
        results[threadId] = ops;
    }

    private void benchMarkRun() {
        while (!RunController.startFlag)
            ;

        int ops = 0;
        while (!RunController.stopFlag) {
            queue.enqueue((int) (Math.random() * keyRange));
            queue.dequeue();
            ops += 2;
            RunController.globalOps.addAndGet(2);
        }
        results[threadId] = ops;
    }

    @Override
    public void run() {
        if (testSanity)
            sanityRun();
        else
            benchMarkRun();
    }
}
