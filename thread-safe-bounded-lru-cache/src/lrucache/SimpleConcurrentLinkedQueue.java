package lrucache;

import java.util.concurrent.atomic.AtomicReference;

public class SimpleConcurrentLinkedQueue<E> {

    static class Node<E> {
        final E item;
        final AtomicReference<Node<E>> next;

        Node(E item) {
            this.item = item;
            this.next = new AtomicReference<>(null);
        }
    }

    // Dummy head node simplifies boundary conditions (empty vs non-empty queue)
    private final AtomicReference<Node<E>> head;
    private final AtomicReference<Node<E>> tail;

    public SimpleConcurrentLinkedQueue() {
        Node<E> dummy = new Node<>(null);
        this.head = new AtomicReference<>(dummy);
        this.tail = new AtomicReference<>(dummy);
    }

    // --- LOCK-FREE OFFER (PUSH) ---
    public boolean offer(E item) {
        if (item == null) throw new NullPointerException();
        Node<E> newNode = new Node<>(item);

        while (true) {
            Node<E> curTail = tail.get();
            Node<E> tailNext = curTail.next.get();

            // Verify tail hasn't changed
            if (curTail == tail.get()) {
                if (tailNext != null) {
                    // Tail was lagging behind another thread's insertion; help advance it
                    tail.compareAndSet(curTail, tailNext);
                } else {
                    // Attempt to append newNode to end of queue via CAS
                    if (curTail.next.compareAndSet(null, newNode)) {
                        // Success! Advance tail pointer to newNode (best-effort)
                        tail.compareAndSet(curTail, newNode);
                        return true;
                    }
                }
            }
        }
    }

    // --- LOCK-FREE POLL (POP) ---
    public E poll() {
        while (true) {
            Node<E> curHead = head.get();
            Node<E> curTail = tail.get();
            Node<E> firstNode = curHead.next.get();

            if (curHead == head.get()) {
                if (curHead == curTail) {
                    if (firstNode == null) {
                        return null; // Queue is empty
                    }
                    // Tail is lagging behind head; advance it
                    tail.compareAndSet(curTail, firstNode);
                } else {
                    // Read value before advancing head
                    E item = firstNode.item;
                    // Attempt to swing head pointer to next node
                    if (head.compareAndSet(curHead, firstNode)) {
                        return item; // Successfully popped
                    }
                }
            }
        }
    }
}
