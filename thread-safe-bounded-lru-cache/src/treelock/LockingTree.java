package treelock;

import java.util.*;

public class LockingTree {

    public static class TreeNode {
        int id;
        TreeNode parent;
        List<TreeNode> children = new ArrayList<>();

        boolean isLocked = false;
        Integer lockedByUserId = null;
        int lockedDescendantCount = 0; // Tracks count of locked descendants in O(1)

        public TreeNode(int id, TreeNode parent) {
            this.id = id;
            this.parent = parent;
        }
    }

    /**
     * Locks the given node if unlocked, no locked ancestors, and no locked descendants.
     * Time Complexity: O(H)
     */
    public boolean lock(TreeNode node, int userId) {
        if (node == null || node.isLocked || node.lockedDescendantCount > 0) {
            return false;
        }

        if (hasLockedAncestors(node)) {
            return false;
        }

        // Apply Lock
        node.isLocked = true;
        node.lockedByUserId = userId;

        // Update ancestor counts
        updateAncestorLockedCount(node, 1);
        return true;
    }

    /**
     * Unlocks the node if locked by the specified user.
     * Time Complexity: O(H)
     */
    public boolean unlock(TreeNode node, int userId) {
        if (node == null || !node.isLocked || node.lockedByUserId == null || node.lockedByUserId != userId) {
            return false;
        }

        // Apply Unlock
        node.isLocked = false;
        node.lockedByUserId = null;

        // Update ancestor counts
        updateAncestorLockedCount(node, -1);
        return true;
    }

    /**
     * Upgrades node if:
     * 1. Unlocked & no locked ancestors
     * 2. At least 1 locked descendant
     * Unlocks all locked descendants and locks current node.
     * Time Complexity: O(H + M) where M is the number of locked descendants
     */
    public boolean upgrade(TreeNode node, int userId) {
        if (node == null || node.isLocked || node.lockedDescendantCount == 0) {
            return false;
        }

        if (hasLockedAncestors(node)) {
            return false;
        }

        // Collect all currently locked descendants
        List<TreeNode> lockedDescendants = new ArrayList<>();
        getLockedDescendants(node, lockedDescendants);

        // Unlock all locked descendants
        for (TreeNode desc : lockedDescendants) {
            // Internal force unlock (ignoring userId match requirement for upgrade)
            desc.isLocked = false;
            desc.lockedByUserId = null;
            updateAncestorLockedCount(desc, -1);
        }

        // Lock the current node
        node.isLocked = true;
        node.lockedByUserId = userId;
        updateAncestorLockedCount(node, 1);

        return true;
    }

    // --- Helper Methods ---

    private boolean hasLockedAncestors(TreeNode node) {
        TreeNode curr = node.parent;
        while (curr != null) {
            if (curr.isLocked) {
                return true;
            }
            curr = curr.parent;
        }
        return false;
    }

    private void updateAncestorLockedCount(TreeNode node, int delta) {
        TreeNode curr = node.parent;
        while (curr != null) {
            curr.lockedDescendantCount += delta;
            curr = curr.parent;
        }
    }

    private void getLockedDescendants(TreeNode node, List<TreeNode> result) {
        if (node == null) return;

        for (TreeNode child : node.children) {
            if (child.isLocked) {
                result.add(child);
            }
            // Only recurse down children that actually have locked descendants
            if (child.lockedDescendantCount > 0) {
                getLockedDescendants(child, result);
            }
        }
    }
}