package treelock;

import java.util.List;

/*
  1. lock(node, userId)

Lock a node if:

* The node is currently unlocked.
* None of its ancestors are locked.
* None of its descendants are locked.

Return true if successful, otherwise false.
  */

/*
      A
    / | \
   B  C  D
  / \
 E   F

 lock(E,1) → true

 lock(B,2)false

 upgrade(B,2) unlock e lock b woth id 2

*/

/*
2. unlock(node, userId)

Unlock only if:

* The node is locked.
* It was locked by the same userId.

Return true if successful.
*/
/*
3. upgrade(node, userId)

Upgrade means:

* The node itself is unlocked.
* None of its ancestors are locked.
* At least one descendant is locked.
* All locked descendants are unlocked.
* Then the current node is locked by userId.

Return whether the upgrade succeeded.
*/
public class Tree{
    class TreeNode{
        TreeNode parent;
        List<TreeNode> children;
        boolean isLocked;
        Integer userId;
        int val;
        int lockedDescendantsCount;

        public TreeNode(int val, TreeNode parent, List<TreeNode> children){
            this.val = val;
            this.parent = parent;
            this.children = children;
            this.isLocked = false;
            this.userId = null;
            this.lockedDescendantsCount = 0;
        }
    }

    TreeNode root;

    public Tree(){
        //
    }

    private boolean hasLockedAncestors(TreeNode node){
        if(node==null)
            return false;

        TreeNode ptr = node.parent;
        while(ptr!=null){
            if(ptr.isLocked)
                return true;

            ptr = ptr.parent;
        }

        return false;
    }

    private void updateDescendantsCountInAncestors(TreeNode node, int delta){
        if(node==null)
            return;

        TreeNode ptr = node.parent;
        while(ptr!=null){
            ptr.lockedDescendantsCount += delta;
            ptr = ptr.parent;
        }
    }

    public boolean lock(TreeNode node, int userId){
        if(node!=null && !node.isLocked && node.lockedDescendantsCount==0 && !hasLockedAncestors(node)){
            node.userId = userId;
            node.isLocked = true;
            updateDescendantsCountInAncestors(node, 1);

            return true;
        }
        else return false;
    }

    public boolean unlock(TreeNode node, int userId){
        if(node==null || !node.isLocked || node.userId==null || node.userId != userId)
            return false;

        node.userId = null;
        node.isLocked = false;
        updateDescendantsCountInAncestors(node, -1);

        return true;
    }

    private void unlockAllDescendants(TreeNode node, int userId){
        if(node==null || node.children.isEmpty())
            return;

        for(TreeNode child : node.children){
            if(child==null)
                continue;

            if(child.isLocked)
                unlock(child, userId);

            if(child.lockedDescendantsCount > 0)
                unlockAllDescendants(child, userId);
        }
    }

    public boolean upgrade(TreeNode node, int userId){
        if(node==null || node.isLocked || node.lockedDescendantsCount==0 || hasLockedAncestors(node))
            return false;

        unlockAllDescendants(node, userId);

        node.userId = userId;
        node.isLocked = true;
        updateDescendantsCountInAncestors(node, 1);

        return true;
    }

}
