package asynchronousjobscheduler;

import java.util.PriorityQueue;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

public class AsynchronousJobScheduler {

    static class Job {
        private final Runnable task;
        private final long submittedTime;
        private final long startBy;

        Job(Runnable task, long submittedTime, long startBy) {
            this.task = task;
            this.submittedTime = submittedTime;
            this.startBy = startBy;
        }

        void run() {
            task.run();
        }
    }

    // Thread-safe PriorityQueue guarded by lock
    private final PriorityQueue<Job> jobQueue;
    private final ReentrantLock lock = new ReentrantLock();
    private final Condition jobAvailable = lock.newCondition();
    private volatile boolean isRunning = true;
    private final Worker[] workerPool;

    public AsynchronousJobScheduler(int numWorkers) {
        this.jobQueue = new PriorityQueue<>((j1, j2) -> {
            if (j1.startBy == j2.startBy) {
                return Long.compare(j1.submittedTime, j2.submittedTime);
            }
            return Long.compare(j1.startBy, j2.startBy);
        });

        this.workerPool = new Worker[numWorkers];
        for (int i = 0; i < numWorkers; i++) {
            workerPool[i] = new Worker("Scheduler-Worker-" + i);
            workerPool[i].start(); // Starts worker thread lifecycle
        }
    }

    public void submitJob(Runnable task, long delayInMs) {
        long now = System.currentTimeMillis();
        Job newJob = new Job(task, now, now + delayInMs);

        lock.lock();
        try {
            jobQueue.offer(newJob);

            // If the newly inserted job is at the top of the heap,
            // wake up sleeping workers so they update their wait timers!
            if (jobQueue.peek() == newJob) {
                jobAvailable.signalAll();
            }
        } finally {
            lock.unlock();
        }
    }

    class Worker extends Thread {
        public Worker(String name) {
            super(name);
        }

        @Override
        public void run() {
            while (isRunning) {
                Job jobToExecute = null;

                lock.lock();
                try {
                    while (jobQueue.isEmpty() && isRunning) {
                        jobAvailable.await(); // Sleep efficiently until a job arrives
                    }

                    if (!isRunning) break;

                    long now = System.currentTimeMillis();
                    Job head = jobQueue.peek();

                    if (head.startBy <= now) {
                        // Job is due! Remove from queue and assign to this thread
                        jobToExecute = jobQueue.poll();
                    } else {
                        // Job is in the future. Sleep for remaining delay offset
                        long timeToWaitMs = head.startBy - now;
                        jobAvailable.awaitNanos(timeToWaitMs * 1_000_000L);
                    }
                } catch (InterruptedException e) {
                    // Shutdown signal or interrupted wait
                    Thread.currentThread().interrupt();
                    break;
                } finally {
                    lock.unlock();
                }

                // Execute task OUTSIDE the lock so other workers can process queue
                if (jobToExecute != null) {
                    try {
                        jobToExecute.run();
                    } catch (Throwable t) {
                        System.err.println("Task execution failed: " + t.getMessage());
                    }
                }
            }
        }
    }

    public void shutdown() {
        isRunning = false;
        lock.lock();
        try {
            jobAvailable.signalAll(); // Wake up all threads to exit loop
        } finally {
            lock.unlock();
        }
    }
}


