// Group 3 - Phase 4 - Question 2 (Index Tree) - Source Code
package BinarySearchTree;

/**
 * A binary search tree: extends BinaryTree and implements the SearchTree
 * interface, ordering elements using their natural ordering (compareTo()).
 * @author
 **/
public class BinarySearchTree<E extends Comparable<E>> extends BinaryTree<E>
        implements SearchTree<E> {

    /** Construct an empty binary search tree. */
    public BinarySearchTree() {
        super();
    }

    // set by the add helper: true if the item was inserted
    private boolean addBoolean;

    /**
     * Insert item where it belongs in the tree, using compareTo() at each
     * node to decide whether to go left or right.
     * @param item The item to be inserted
     * @return true if the item is inserted, false if the
     *         item was already in the tree.
     */
    public boolean add(E item) {
        root = add(root, item);
        return addBoolean;
    }

    // adds item below localRoot and returns the root of that subtree
    private Node<E> add(Node<E> localRoot, E item) {
        if (localRoot == null) {
            addBoolean = true;                // found an empty spot, inserted
            return new Node<>(item);
        }
        int num = item.compareTo(localRoot.data);
        if (num < 0) {
            localRoot.left = add(localRoot.left, item);
        } else if (num > 0) {
            localRoot.right = add(localRoot.right, item);
        } else {
            addBoolean = false;               // equal: already in the tree
        }
        return localRoot;                    // always give the node back unchanged
    }

    /**
     * Find an object in the tree.
     * @param target The item being sought
     * @return A reference to the object in the tree that compares
     *         equal as determined by compareTo to the target. If not found
     *         null is returned.
     */
    public E find(E target) {
        return find(root, target);
    }

    // searches the subtree that starts at localRoot
    private E find(Node<E> localRoot, E target) {
        if (localRoot == null) {
            return null;
        }
        int num = target.compareTo(localRoot.data);

        if (num < 0) {
            return find(localRoot.left, target);
        }
        else if (num > 0) {
            return find(localRoot.right, target);
        }
        else if (num == 0) {
            return localRoot.data;
        }
        return null;
    }

    /**
     * Determine if an item is in the tree.
     * @param target Item being sought in tree
     * @return true If the item is in the tree, false otherwise
     */
    public boolean contains(E target) {
        return find(target) != null;
    }

    // set by the delete helper: the item that was removed, or null
    private E deleteStoredItem;

    /**
     * Removes target from tree, maintaining the binary-search-tree
     * property.
     * @param target Item to be removed
     * @return A reference to the object in the tree that compares
     * equal as determined by compareTo to the target. If not found
     * null is returned.
     * @post target is not in the tree
     */
    public E delete(E target) {
        root = delete(root, target);
        return deleteStoredItem;
    }

    // deletes target below localRoot and returns the root of that subtree
    private Node<E> delete(Node<E> localRoot, E target) {
        if (localRoot == null) {
            deleteStoredItem = null;                  // not in the tree
            return null;
        }
        int num = target.compareTo(localRoot.data);
        if (num < 0) {
            localRoot.left = delete(localRoot.left, target);
            return localRoot;
        } else if (num > 0) {
            localRoot.right = delete(localRoot.right, target);
            return localRoot;
        }

        // found it
        if (localRoot.left == null && localRoot.right == null) {
            deleteStoredItem = localRoot.data;        // leaf
            return null;
        } else if (localRoot.left == null) {
            deleteStoredItem = localRoot.data;        // only right child
            return localRoot.right;
        } else if (localRoot.right == null) {
            deleteStoredItem = localRoot.data;        // only left child
            return localRoot.left;
        } else {
            E removed = localRoot.data;           // two children: save first
            Node<E> succ = localRoot.right;
            while (succ.left != null) {
                succ = succ.left;
            }
            localRoot.data = succ.data;
            localRoot.right = delete(localRoot.right, succ.data);
            deleteStoredItem = removed;               // set after the recursive call
            return localRoot;
        }
    }

    /**
     * Removes target from tree.
     * @param target Item to be removed
     * @return true if the object was in the tree, false otherwise
     * @post target is not in the tree
     */
    public boolean remove(E target) {
        return delete(target) != null;
    }

    /** Prints every item in order, one per line, using an inorder traversal. */
    public void printOrderedData() {
        printOrderedData(root);
    }

    // inorder traversal: left subtree, then this node, then right subtree
    private void printOrderedData(Node<E> root) {
        if (root == null) {
            return;
        }
        if (root.left != null) {
            printOrderedData(root.left);
        }

        System.out.println(root.data);

        if (root.right != null) {
            printOrderedData(root.right);
        }
    }
}
