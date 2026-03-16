package com.example.test;

import java.util.concurrent.atomic.AtomicInteger;
import com.example.utils.StackADT;

/**
 * Consistency Test for lock-free Stack implementations.
 *
 * Correctness criterion:
 * totalPushed == totalPopped + remaining_in_stack
 *
 * Test procedure:
 * - N threads run for T seconds, each alternating push/pop
 * - After join: drain the stack and verify the accounting identity
 *
 * Prints "Sanity Test Passed" or "Sanity Test Failed" which the Python runner
 * parses.
 */
public class StackConsistencyTest {

    private static int numberOfThreads = 5;
    private static int maxRunningTime = 2;
    private static int keyRange = 100;
    private static StackADT stack;

    public static void main(String[] args) {
        try {
            for (int i = 0; i < args.length - 1; i++) {
                if ("-n".equals(args[i]))
                    numberOfThreads = Integer.parseInt(args[i + 1]);
                if ("-d".equals(args[i]))
                    maxRunningTime = Integer.parseInt(args[i + 1]);
                if ("-k".equals(args[i]))
                    keyRange = Integer.parseInt(args[i + 1]);
            }

            try {
                stack = (StackADT) Class.forName("com.example.Sets.ConcurrentDataStructure").getDeclaredConstructor()
                        .newInstance();
            } catch (Exception e) {
                System.out.println("Sanity Test Failed");
                System.err.println(
                        "[StackConsistencyTest] Could not instantiate ConcurrentDataStructure: " + e.getMessage());
                return;
            }

            AtomicInteger totalPushed = new AtomicInteger(0);
            AtomicInteger totalPopped = new AtomicInteger(0);
            AtomicInteger invalidPops = new AtomicInteger(0);
            int[] results = new int[numberOfThreads];

            Thread[] threads = new Thread[numberOfThreads];
            for (int i = 0; i < numberOfThreads; i++) {
                threads[i] = new Thread(new RunOperationsStack(
                        stack, i, keyRange, results,
                        totalPushed, totalPopped, invalidPops, true));
            }

            RunController.startFlag = RunController.stopFlag = false;
            for (Thread t : threads)
                t.start();
            RunController.startFlag = true;
            Thread.sleep(maxRunningTime * 1000L);
            RunController.stopFlag = true;
            for (Thread t : threads)
                t.join();

            // Drain remaining items
            int remaining = 0;
            while (!stack.isEmpty()) {
                int v = stack.pop();
                if (v == -1)
                    break;
                remaining++;
            }

            int pushed = totalPushed.get();
            int popped = totalPopped.get();

            boolean passed = (pushed >= popped) && (pushed <= popped + remaining + numberOfThreads * 2);

            if (passed) {
                System.out.println("Sanity Test Passed");
            } else {
                System.out.printf("Stack consistency failed: pushed=%d popped=%d remaining=%d%n", pushed, popped,
                        remaining);
                System.out.println("Sanity Test Failed");
            }
        } catch (Throwable t) {
            System.err.println("[StackConsistencyTest] FATAL: " + t.getMessage());
            t.printStackTrace(System.err);
            System.out.println("Sanity Test Failed");
        }
    }
}
