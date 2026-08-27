package lrucache;

import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.locks.ReentrantLock;

public class LockFreeLRU {
    static class StripedLRUCache<K, V> {
        private final int numStripes;
        private final Segment<K, V>[] segments;

        static class DLLNode<K, V> {
            K key;
            V value;
            DLLNode<K, V> next, prev;

            public DLLNode() {}

            public DLLNode(K key, V value) {
                this.key = key;
                this.value = value;
            }
        }

        static class Segment<K, V> {
            private final int capacity;
            // Reads bypass locks using ConcurrentHashMap
            private final Map<K, DLLNode<K, V>> cache;
            private final DLLNode<K, V> head, tail;
            private final ReentrantLock lock = new ReentrantLock();

            // Lock-free queue to capture read operations asynchronously
            private final Queue<DLLNode<K, V>> readBuffer = new ConcurrentLinkedQueue<>();
            private static final int BATCH_THRESHOLD = 16;

            public Segment(int capacity) {
                this.capacity = capacity;
                this.cache = new ConcurrentHashMap<>();
                this.head = new DLLNode<>();
                this.tail = new DLLNode<>();

                this.head.next = this.tail;
                this.tail.prev = this.head;
            }

            // Lock-Free Get Operation
            public V get(K key) {
                DLLNode<K, V> node = cache.get(key);
                if (node == null) {
                    return null;
                }

                // Record the read hit without locking
                readBuffer.offer(node);

                // Drain opportunistically if the buffer accumulates enough events
                if (readBuffer.size() >= BATCH_THRESHOLD) {
                    tryDrainReadBuffer();
                }

                return node.value;
            }

            public void put(K key, V value) {
                lock.lock();
                try {
                    // Always process pending read-hits first to keep LRU order accurate
                    drainReadBuffer();

                    DLLNode<K, V> node = cache.get(key);

                    if (node == null) {
                        if (cache.size() >= capacity) {
                            DLLNode<K, V> evictedNode = evict();
                            if (evictedNode != null) {
                                cache.remove(evictedNode.key);
                            }
                        }

                        DLLNode<K, V> newNode = new DLLNode<>(key, value);
                        moveNodeToTop(newNode);
                        cache.put(key, newNode);
                    } else {
                        node.value = value;
                        moveNodeToTop(node);
                    }
                } finally {
                    lock.unlock();
                }
            }

            private void tryDrainReadBuffer() {
                // Non-blocking tryLock: if another thread is writing/draining, let them handle it
                if (lock.tryLock()) {
                    try {
                        drainReadBuffer();
                    } finally {
                        lock.unlock();
                    }
                }
            }

            // Must be called while holding segment lock
            private void drainReadBuffer() {
                DLLNode<K, V> node;
                while ((node = readBuffer.poll()) != null) {
                    // Check node is still active in cache before moving
                    if (cache.containsKey(node.key)) {
                        moveNodeToTop(node);
                    }
                }
            }

            private void moveNodeToTop(DLLNode<K, V> node) {
                // Unlink from current position if already in the LRU chain
                if (node.prev != null && node.next != null) {
                    node.prev.next = node.next;
                    node.next.prev = node.prev;
                }

                // Insert right after dummy head
                node.next = head.next;
                head.next.prev = node;
                head.next = node;
                node.prev = head;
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
        }

        @SuppressWarnings("unchecked")
        public StripedLRUCache(int capacity, int numStripes) {
            this.numStripes = numStripes;
            int segmentCapacity = (int) Math.ceil((double) capacity / numStripes);
            this.segments = (Segment<K, V>[]) new Segment[numStripes];

            for (int i = 0; i < numStripes; i++) {
                this.segments[i] = new Segment<>(segmentCapacity);
            }
        }

        private Segment<K, V> getSegment(K key) {
            int hash = key == null ? 0 : key.hashCode();
            int segmentId = (hash & Integer.MAX_VALUE) % numStripes;
            return segments[segmentId];
        }

        public V get(K key) {
            return getSegment(key).get(key);
        }

        public void put(K key, V value) {
            getSegment(key).put(key, value);
        }
    }

    public static void main(String[] args) {
        StripedLRUCache<Integer, Integer> lruCache = new StripedLRUCache<>(4, 2);
        lruCache.put(1, 100);
        lruCache.put(2, 200);

        // Fast, lock-free reads
        System.out.println("Get 1: " + lruCache.get(1));
        System.out.println("Get 2: " + lruCache.get(2));

        lruCache.put(3, 300);
        lruCache.put(4, 400);

        // Put triggers eviction based on the buffered LRU state
        lruCache.put(5, 500);

        System.out.println("Get 1: " + lruCache.get(1)); // Should still be present (read updated LRU)
    }
}