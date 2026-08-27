package interviewdayprep;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

public class Submission {
    public static void main(String[] args){
        StripedLRUCache<Integer, Integer> myScalableCache = new StripedLRUCache<Integer, Integer>(1, 4);
        myScalableCache.put(1,1);
        myScalableCache.put(2,2);
        myScalableCache.put(3,3);
        myScalableCache.put(4,4);
        myScalableCache.get(1);
        myScalableCache.put(5,5);

        System.out.println(myScalableCache.get(1));
        System.out.println(myScalableCache.get(2));
    }
}
class StripedLRUCache<K, V>{
    private final int numSegments;
    private final int capacity;
    private final LRUCache<K, V>[] segments;

    StripedLRUCache(int numSegments, int capacity){
        this.numSegments = numSegments;
        this.capacity = capacity;
        int entriesPerSegment = (int) Math.ceil((double)capacity / numSegments);
        this.segments = (LRUCache<K, V>[]) new LRUCache[numSegments];

        for(int i=0; i<numSegments; i++){
            this.segments[i] = new LRUCache<K, V>(entriesPerSegment);
        }
    }

    private LRUCache<K, V> getSegment(K key){
        int hashCode;
        if(key==null)
            hashCode = 0;
        else
            hashCode = key.hashCode();

        int segmentId = (hashCode & Integer.MAX_VALUE) % numSegments;
        return segments[segmentId];
    }
    public V get(K key){
        LRUCache<K, V> segment = getSegment(key);
        return segment.get(key);
    }

    public void put(K key, V value){
        LRUCache<K, V> segment = getSegment(key);
        segment.put(key, value);
    }
}



class LRUCache<K, V>{
    private static class DLLNode<K, V>{
        private DLLNode<K, V> prev, next;
        private K key;
        private volatile V value;

        DLLNode(){}
        DLLNode(K key, V value){
            this.key = key;
            this.value = value;
        }

    }

    private final int capacity;
    private final Map<K, DLLNode<K,V>> cache;
    private final DLLNode<K,V> head, tail;
    private final ReentrantLock lock;
    private final ConcurrentLinkedQueue<DLLNode<K,V>> buffer;
    private final AtomicInteger bufferSize;
    private final int BUFFER_THRESHOLD = 16;

    public LRUCache(int capacity){
        this.capacity = capacity;
        this.cache = new ConcurrentHashMap<>();

        this.head = new DLLNode<K, V>();
        this.tail = new DLLNode<K, V>();
        this.head.next = tail;
        this.tail.prev = head;
        this.lock = new ReentrantLock();
        this.buffer = new ConcurrentLinkedQueue<>();
        this.bufferSize = new AtomicInteger(0);
    }

    public V get(K key){
        if(cache.containsKey(key)){
            DLLNode<K, V> node = cache.get(key);
            //needs synchronized access
            //moveNodeToTop(node);
            //buffer the updates instead
            buffer.offer(node);
            if(bufferSize.incrementAndGet()>=BUFFER_THRESHOLD)
                tryDrainBuffer();

            return node.value;
        }

        return null;
    }

    private void tryDrainBuffer(){
        boolean lockAcquired = lock.tryLock();

        if(lockAcquired){
            try{
                drainBuffer();
            }
            finally {
                lock.unlock();
            }
        }
    }

    private void drainBuffer(){
        DLLNode<K, V> node;
        while((node = buffer.poll())!=null){
            bufferSize.decrementAndGet();
            if(cache.containsKey(node.key) && cache.get(node.key) == node)
                moveNodeToTop(node);
        }
    }

    private void moveNodeToTop(DLLNode<K, V> node){
        if(head.next==node)
            return;

        if(node.next!=null && node.prev!=null){
            node.next.prev = node.prev;
            node.prev.next = node.next;
            node.next = null;
            node.prev = null;
        }

        node.next = head.next;
        head.next.prev = node;
        node.prev = head;
        head.next= node;
    }
    private DLLNode<K, V> evict(){
        DLLNode<K, V> nodeToEvict = tail.prev;
        if(nodeToEvict==head)
            return null;
        nodeToEvict.prev.next= tail;
        tail.prev = nodeToEvict.prev;
        nodeToEvict.next= null;
        nodeToEvict.prev = null;

        return nodeToEvict;
    }

    public void put(K key, V value){
        lock.lock();

        try{
            drainBuffer();
            DLLNode<K,V> node = cache.get(key);

            if(node==null){
                if(cache.size()==capacity){
                    DLLNode<K, V> evictedNode = evict();

                    if(evictedNode!=null)
                        cache.remove(evictedNode.key);
                }

                DLLNode<K, V> newNode = new DLLNode<K, V>(key, value);
                moveNodeToTop(newNode);
                cache.put(key, newNode);
            }
            else{
                node.value = value;
                moveNodeToTop(node);
            }
        }
        finally{
            lock.unlock();
        }
    }

}
