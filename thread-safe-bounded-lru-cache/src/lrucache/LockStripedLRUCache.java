package lrucache;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

public class LockStripedLRUCache<K,V>{
    private final int capacity;
    private final int numStripes;
    private final Segment<K, V>[] segments;

    static class DLLNode<K, V>{
        K key;
        V value;
        DLLNode<K, V> next, prev;

        public DLLNode(){}
        public DLLNode(K key, V value){
            this.key = key;
            this.value = value;
        }
    }

    static class Segment<K, V> {
        //LRU Cache Segment
        private final int capacity;
        private final Map<K, DLLNode<K, V>> cache;
        private final DLLNode<K, V> head, tail;
        private final ReentrantLock lock = new ReentrantLock();

        public Segment(int capacity) {
            this.capacity = capacity;
            this.cache = new HashMap<>();
            this.head = new DLLNode<>();
            this.tail = new DLLNode<>();

            this.head.next = this.tail;
            this.tail.prev = this.head;
        }

        private void moveNodeToTop(DLLNode<K, V> node) {
            if (node.prev != null && node.next != null) {
                node.prev.next = node.next;
                node.next.prev = node.prev;

                node.next = null;
                node.prev = null;
            }

            node.next = head.next;
            head.next.prev = node;
            head.next = node;
            node.prev = head;
        }

        V get(K key) {
            lock.lock();
            try{
                DLLNode<K, V> node = cache.get(key);
                if (node==null) {
                    return null;
                }

                moveNodeToTop(node);
                return node.value;
            }
            finally {
                lock.unlock();
            }
        }

        private DLLNode<K, V> evict() {
            DLLNode<K, V> nodeToEvict = tail.prev;
            if (nodeToEvict == head) {
                return null; // Empty list guard
            }

            nodeToEvict.prev.next = tail;
            tail.prev = nodeToEvict.prev;

            nodeToEvict.next = null;
            nodeToEvict.prev = null;

            return nodeToEvict;
        }

        void put(K key, V value) {
            lock.lock();

            try{
                DLLNode<K, V> node = cache.get(key);

                if (node==null) {
                    if (cache.size() >= capacity) {
                        DLLNode<K, V> evictedNode = evict();
                        if(evictedNode==null)
                            return;
                        cache.remove(evictedNode.key);
                    }

                    DLLNode<K, V> newNode = new DLLNode<>(key, value);
                    moveNodeToTop(newNode);
                    cache.put(key, newNode);
                } else {
                    node.value = value;
                    moveNodeToTop(node);
                }
            }
            finally {
                lock.unlock();
            }
        }
    }

    /*
     * capacity = 4
     * numStripes = 2
     * */
    @SuppressWarnings("unchecked")
    public LockStripedLRUCache(int capacity, int numStripes){
        this.capacity = capacity;
        this.numStripes = numStripes;

        int segmentCapacity = (int) Math.ceil(((double)capacity)/numStripes);
        this.segments = (Segment<K, V>[]) new Segment[numStripes];

        for(int i=0; i<numStripes; i++){
            this.segments[i] = new Segment<>(segmentCapacity);
        }
    }

    private Segment<K, V> getSegment(K key){
        // Bitwise AND avoids negative index issue with Integer.MIN_VALUE
        int hash = key == null ? 0 : key.hashCode();
        int segmentId = (hash & Integer.MAX_VALUE) % numStripes;
        return segments[segmentId];
    }

    public V get(K key){
        return getSegment(key).get(key);
    }

    public void put(K key, V value){
        getSegment(key).put(key, value);
    }
}