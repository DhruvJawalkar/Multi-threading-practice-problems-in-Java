package lrucache;

import java.util.concurrent.atomic.AtomicReferenceArray;

public class SimpleConcurrentHashMap<K, V> {

    static class Node<K, V> {
        final K key;
        volatile V value; // Volatile ensures visibility across threads
        final int hash;
        volatile Node<K, V> next; // Volatile linked-list pointer

        Node(int hash, K key, V value, Node<K, V> next) {
            this.hash = hash;
            this.key = key;
            this.value = value;
            this.next = next;
        }
    }

    // AtomicReferenceArray guarantees volatile access semantics for bucket heads
    private final AtomicReferenceArray<Node<K, V>> table;
    private final int capacity;

    public SimpleConcurrentHashMap(int capacity) {
        this.capacity = capacity;
        this.table = new AtomicReferenceArray<>(capacity);
    }

    private int getIndex(Object key) {
        if (key == null) return 0;
        int h = key.hashCode();
        return (h ^ (h >>> 16)) & (capacity - 1); // Standard hash spreading
    }

    // --- LOCK-FREE READ ---
    public V get(K key) {
        int idx = getIndex(key);
        // Volatile read of bucket head (no locks acquired!)
        Node<K, V> curr = table.get(idx);

        while (curr != null) {
            if (curr.key == key || (curr.key != null && curr.key.equals(key))) {
                return curr.value; // Volatile read of value
            }
            curr = curr.next; // Volatile read of next pointer
        }
        return null;
    }

    // --- FINE-GRAINED BUCKET-LOCKED WRITE ---
    public V put(K key, V value) {
        int hash = key.hashCode();
        int idx = getIndex(key);

        while (true) {
            Node<K, V> head = table.get(idx);

            // Case 1: Bucket is completely empty -> Attempt atomic CAS insertion
            if (head == null) {
                Node<K, V> newNode = new Node<>(hash, key, value, null);
                // CAS swap: If table[idx] is still null, set it to newNode atomically
                if (table.compareAndSet(idx, null, newNode)) {
                    return null; // Successfully inserted without any locks
                }
                // CAS failed (another thread inserted first), retry the loop
                continue;
            }

            // Case 2: Bucket has nodes -> Lock ONLY the head node of this bucket
            synchronized (head) {
                // Re-verify head hasn't changed before holding lock
                if (table.get(idx) == head) {
                    Node<K, V> curr = head;
                    while (true) {
                        if (curr.key == key || (curr.key != null && curr.key.equals(key))) {
                            V oldValue = curr.value;
                            curr.value = value; // Update value
                            return oldValue;
                        }
                        if (curr.next == null) {
                            // Append new node to end of bucket chain
                            curr.next = new Node<>(hash, key, value, null);
                            return null;
                        }
                        curr = curr.next;
                    }
                }
            }
        }
    }
}
