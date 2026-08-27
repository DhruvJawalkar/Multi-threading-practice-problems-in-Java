package treelock;

import java.util.*;
import java.util.concurrent.locks.ReentrantLock;

public class ConcurrentLockingTree {

    public static class TreeNode {
        final int id;
        final TreeNode parent;
        final List<TreeNode> children = new ArrayList<>();

        boolean isLocked = false;
        Integer lockedByUserId = null;
        int lockedDescendantCount = 0;

        // Reentrant lock per node
        final ReentrantLock lock = new ReentrantLock();

        public TreeNode(int id, TreeNode parent) {
            this.id = id;
            this.parent = parent;
        }
    }

    /**
     * Helper to lock the entire path from Root down to target Node.
     * Guarantees top-down ordering to prevent deadlocks.
     */
    private List<TreeNode> lockPathFromRoot(TreeNode node) {
        List<TreeNode> path = new ArrayList<>();
        TreeNode curr = node;
        while (curr != null) {
            path.add(curr);
            curr = curr.parent;
        }
        // Top-Down acquisition order: Root -> ... -> Node
        Collections.reverse(path);

        for (TreeNode n : path) {
            n.lock.lock();
        }
        return path;
    }

    /**
     * Helper to unlock a list of nodes in reverse order.
     */
    private void unlockPath(List<TreeNode> path) {
        for (int i = path.size() - 1; i >= 0; i--) {
            path.get(i).lock.unlock();
        }
    }

    public boolean lock(TreeNode node, int userId) {
        // Acquire locks along path from Root to Node
        List<TreeNode> lockedPath = lockPathFromRoot(node);
        try {
            if (node.isLocked || node.lockedDescendantCount > 0 || hasLockedAncestorsUnsafe(node)) {
                return false;
            }

            node.isLocked = true;
            node.lockedByUserId = userId;
            updateAncestorLockedCountUnsafe(node, 1);
            return true;
        } finally {
            unlockPath(lockedPath);
        }
    }

    public boolean unlock(TreeNode node, int userId) {
        List<TreeNode> lockedPath = lockPathFromRoot(node);
        try {
            if (!node.isLocked || node.lockedByUserId == null || node.lockedByUserId != userId) {
                return false;
            }

            node.isLocked = false;
            node.lockedByUserId = null;
            updateAncestorLockedCountUnsafe(node, -1);
            return true;
        } finally {
            unlockPath(lockedPath);
        }
    }

    public boolean upgrade(TreeNode node, int userId) {
        List<TreeNode> lockedPath = lockPathFromRoot(node);
        List<TreeNode> lockedSubtree = new ArrayList<>();

        try {
            if (node.isLocked || node.lockedDescendantCount == 0 || hasLockedAncestorsUnsafe(node)) {
                return false;
            }

            // Lock all descendants in the subtree to safely mutate them
            lockSubtree(node, lockedSubtree);

            // Collect and clear locked descendants
            List<TreeNode> lockedDescendants = new ArrayList<>();
            getLockedDescendantsUnsafe(node, lockedDescendants);

            for (TreeNode desc : lockedDescendants) {
                desc.isLocked = false;
                desc.lockedByUserId = null;
                updateAncestorLockedCountUnsafe(desc, -1);
            }

            node.isLocked = true;
            node.lockedByUserId = userId;
            updateAncestorLockedCountUnsafe(node, 1);

            return true;
        } finally {
            // Unlock subtree first, then path
            unlockSubtree(lockedSubtree);
            unlockPath(lockedPath);
        }
    }

    // --- Unsafe Helpers (Called only while holding appropriate locks) ---

    private boolean hasLockedAncestorsUnsafe(TreeNode node) {
        TreeNode curr = node.parent;
        while (curr != null) {
            if (curr.isLocked) return true;
            curr = curr.parent;
        }
        return false;
    }

    private void updateAncestorLockedCountUnsafe(TreeNode node, int delta) {
        TreeNode curr = node.parent;
        while (curr != null) {
            curr.lockedDescendantCount += delta;
            curr = curr.parent;
        }
    }

    private void lockSubtree(TreeNode node, List<TreeNode> acquiredLocks) {
        for (TreeNode child : node.children) {
            child.lock.lock();
            acquiredLocks.add(child);
            lockSubtree(child, acquiredLocks);
        }
    }

    private void unlockSubtree(List<TreeNode> acquiredLocks) {
        for (int i = acquiredLocks.size() - 1; i >= 0; i--) {
            acquiredLocks.get(i).lock.unlock();
        }
    }

    private void getLockedDescendantsUnsafe(TreeNode node, List<TreeNode> result) {
        for (TreeNode child : node.children) {
            if (child.isLocked) result.add(child);
            if (child.lockedDescendantCount > 0) getLockedDescendantsUnsafe(child, result);
        }
    }
}
