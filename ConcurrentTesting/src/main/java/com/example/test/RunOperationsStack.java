package com.example.test;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;
import com.example.utils.StackADT;

/**
 * Worker thread for Stack consistency and non-blocking tests.
 * Each thread repeatedly pushes and pops values, tracking counts.
 *
 * Shared counters: totalPushed == totalPopped + (items remaining in stack)
 */
public class RunOperationsStack implements Runnable {

    private final StackADT stack;
    private final int threadId;
    private final int keyRange;
    private final boolean testSanity;
    private final int[] results;
    private final AtomicInteger totalPushed;
    private final AtomicInteger totalPopped;

    public RunOperationsStack(
            StackADT stack,
            int threadId,
            int keyRange,
            int[] results,
            AtomicInteger totalPushed,
            AtomicInteger totalPopped,
            AtomicInteger unusedParam, // kept for API compat
            boolean testSanity) throws IOException {
        this.stack = stack;
        this.threadId = threadId;
        this.keyRange = keyRange;
        this.results = results;
        this.totalPushed = totalPushed;
        this.totalPopped = totalPopped;
        this.testSanity = testSanity;
    }

    private void sanityRun() {
        while (!RunController.startFlag)
            ;

        int ops = 0;
        while (!RunController.stopFlag) {
            int val = (int) (Math.random() * keyRange);

            // Push then pop
            stack.push(val);
            totalPushed.incrementAndGet();
            ops++;

            int got = stack.pop();
            if (got != -1) {
                totalPopped.incrementAndGet();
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
            stack.push((int) (Math.random() * keyRange));
            stack.pop();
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
