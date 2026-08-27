package lrucache;

import tokenbucketratelimiter.LockFreeTokenBucket;
import tokenbucketratelimiter.MySubmission;
import tokenbucketratelimiter.TokenBucketRateLimiter;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

public class Main {

    public static void main(String[] args) throws ExecutionException, InterruptedException {
        //testLockStripedLRUCache();
        //testTokenBucketRateLimiter();
        testMySubmission();

    }

    private static void testLockStripedLRUCache(){
        LockStripedLRUCache<Integer, Integer> lruCache = new LockStripedLRUCache<>(2, 1);
        lruCache.put(1, 1);
        lruCache.put(2, 2);

        System.out.println(lruCache.get(1));
        lruCache.put(3, 3);

        System.out.println(lruCache.get(2));
        System.out.println(lruCache.get(1));
    }

    private static void testConcurrentHashMap(){
        // Capacity of 4 ensures collisions (forcing bucket-chaining & synchronized heads)
        SimpleConcurrentHashMap<String, Integer> map = new SimpleConcurrentHashMap<>(4);

        map.put("One", 1);
        map.put("Two", 2);
        map.put("Three", 3);
        map.put("Four", 4);
        map.put("Five", 5); // Causes collision in one of the 4 buckets

        System.out.println("Get 'Three': " + map.get("Three")); // Output: 3
        System.out.println("Get 'Five' : " + map.get("Five"));  // Output: 5
    }

    private static void testConcurrentLinkedQueue(){
        SimpleConcurrentLinkedQueue<Integer> queue = new SimpleConcurrentLinkedQueue<>();

        // 4 Offer operations
        queue.offer(10);
        queue.offer(20);
        queue.offer(30);
        queue.offer(40);

        // 1 Poll operation
        System.out.println("Polled item: " + queue.poll()); // Output: 10
        System.out.println("Polled item: " + queue.poll()); // Output: 20
    }

    private static void testTokenBucketRateLimiter() throws ExecutionException, InterruptedException {
        TokenBucketRateLimiter rateLimiter = new TokenBucketRateLimiter(10, 10);
        Callable<Boolean> apiRequest = () -> {
            //simulate api call
            return rateLimiter.allowRequest(5);
        };

        int numThreads = 4;
        List<Future<Boolean>> results = new ArrayList<>();
        ExecutorService es = Executors.newFixedThreadPool(numThreads);

        for(int i=0; i<numThreads; i++){
            results.add(es.submit(apiRequest));
        }

        for(int i=0; i<numThreads; i++){
            System.out.println(results.get(i).get());
        }
    }

    private static void testMySubmission() throws ExecutionException, InterruptedException {
        MySubmission rateLimiter = new MySubmission(4, 1);
        Callable<Boolean> apiRequest = () -> {
            //simulate api call
            return rateLimiter.allowRequest(2);
        };

        int numThreads = 4;
        List<Future<Boolean>> results = new ArrayList<>();
        ExecutorService es = Executors.newFixedThreadPool(numThreads);

        for(int i=0; i<numThreads; i++){
            results.add(es.submit(apiRequest));
        }

        for(int i=0; i<numThreads; i++){
            System.out.println(results.get(i).get());
        }
    }
}

