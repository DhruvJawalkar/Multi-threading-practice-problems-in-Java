package asynchronousjobscheduler;

import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;

public class MySubmission {
    class Job{
        private Runnable task;
        private long submittedTime;
        private long startBy;
        private long startTime;
        private long endTime;

        Job(Runnable task, long submittedTime, long startBy){
            this.task = task;
            this.submittedTime = submittedTime;
            this.startBy = startBy;
        }

        void run(){
            this.startTime = System.currentTimeMillis();
            task.run();
            this.endTime = System.currentTimeMillis();
        }
    }

    PriorityQueue<Job> jobQueue = new PriorityQueue<>((j1, j2) -> {
        if(j1.startBy == j2.startBy){
            return Long.compare(j1.submittedTime, j2.submittedTime);
        }
        else return Long.compare(j1.startBy, j2.startBy);
    });
    private final int numWorkers;
    private final int numWorkerPools;
    private List<List<Worker>> workerPools;

    class Worker extends Thread{

        private void sleep(int timeInMillis){
            try {
                Thread.sleep(timeInMillis);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }

        public void start(){
            if(jobQueue.isEmpty()) {
                sleep(5000);
            }

            Job dueJob = jobQueue.peek();
            long now = System.currentTimeMillis();

            if(dueJob!=null && dueJob.startBy > now) {
                try {
                    sleep(dueJob.startBy - now);

                    dueJob.run();
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }
            else if(dueJob!=null){
                jobQueue.poll().run();
                //dueJob.run();
            }
        }
    }

    public MySubmission(int numWorkers, int numWorkerPools){
        this.numWorkers = numWorkers;
        this.numWorkerPools = numWorkerPools;
        this.workerPools = new ArrayList<>();

        for(int i=0; i<numWorkerPools; i++){
            List<Worker> workerPool = new ArrayList<>();
            workerPool.add(new Worker());
            workerPools.add(workerPool);
        }

    }

    public void submitJob(Runnable task, int delayInMs){
        long now = System.currentTimeMillis();
        Job newJob = new Job(task, now, now + delayInMs);

        jobQueue.offer(newJob);
    }
}