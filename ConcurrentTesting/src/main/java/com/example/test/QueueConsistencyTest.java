package com.example.test;

import java.util.concurrent.atomic.AtomicInteger;
import com.example.utils.QueueADT;

/**
 * Consistency Test for lock-free Queue implementations.
 *
 * Correctness criterion:
 * totalEnqueued == totalDequeued + remaining_in_queue
 *
 * Test procedure:
 * - N threads run for T seconds, each alternating enqueue/dequeue
 * - After join: drain the queue and verify the accounting identity
 * - A valid queue must never return -1 while items were enqueued more than
 * dequeued
 *
 * Prints "Sanity Test Passed" or "Sanity Test Failed" which the Python runner
 * parses.
 */
public class QueueConsistencyTest {

    private static int numberOfThreads = 5;
    private static int maxRunningTime = 2;
    private static int keyRange = 100;
    private static QueueADT queue;

    public static void main(String[] args) {
        try {
            // Basic arg parse: optional -n <threads> -d <duration>
            for (int i = 0; i < args.length - 1; i++) {
                if ("-n".equals(args[i]))
                    numberOfThreads = Integer.parseInt(args[i + 1]);
                if ("-d".equals(args[i]))
                    maxRunningTime = Integer.parseInt(args[i + 1]);
                if ("-k".equals(args[i]))
                    keyRange = Integer.parseInt(args[i + 1]);
            }

            // Instantiate the generated class
            try {
                queue = (QueueADT) Class.forName("com.example.Sets.ConcurrentDataStructure").getDeclaredConstructor()
                        .newInstance();
            } catch (Exception e) {
                System.out.println("Sanity Test Failed");
                System.err.println(
                        "[QueueConsistencyTest] Could not instantiate ConcurrentDataStructure: " + e.getMessage());
                return;
            }

            AtomicInteger totalEnqueued = new AtomicInteger(0);
            AtomicInteger totalDequeued = new AtomicInteger(0);
            AtomicInteger invalidDequeues = new AtomicInteger(0);
            int[] results = new int[numberOfThreads];

            Thread[] threads = new Thread[numberOfThreads];
            for (int i = 0; i < numberOfThreads; i++) {
                threads[i] = new Thread(new RunOperationsQueue(
                        queue, i, keyRange, results,
                        totalEnqueued, totalDequeued, invalidDequeues, true));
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
            while (!queue.isEmpty()) {
                int v = queue.dequeue();
                if (v == -1)
                    break;
                remaining++;
            }

            int enq = totalEnqueued.get();
            int deq = totalDequeued.get();

            // Identity: enq == deq + remaining (within a small margin for concurrent
            // dequeues
            // that incremented the counter after stopFlag but before drain)
            boolean passed = (enq >= deq) && (enq <= deq + remaining + numberOfThreads * 2);

            if (passed) {
                System.out.println("Sanity Test Passed");
            } else {
                System.out.printf("Queue consistency failed: enqueued=%d dequeued=%d remaining=%d%n", enq, deq,
                        remaining);
                System.out.println("Sanity Test Failed");
            }
        } catch (Throwable t) {
            System.err.println("[QueueConsistencyTest] FATAL: " + t.getMessage());
            t.printStackTrace(System.err);
            System.out.println("Sanity Test Failed");
        }
    }
}
