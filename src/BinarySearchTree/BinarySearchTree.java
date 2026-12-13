package BinarySearchTree;

/** A binary search tree ordered by compareTo(). (From Lab 7.) */
public class BinarySearchTree<E extends Comparable<E>> extends BinaryTree<E> {

    // set by the private add method to report whether the item was inserted
    private boolean addBoolean;

    /**
     * Inserts an item where it belongs in the tree.
     * @param target The item to insert
     * @return true if it was inserted, false if it was already in the tree
     */
    public boolean add(E target) {
        root = add(root, target);
        return addBoolean;
    }

    // returns the local root after inserting item somewhere below it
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
        return localRoot;
    }

    /**
     * Finds an item in the tree.
     * @param target The item being sought
     * @return The item in the tree that is equal to target by compareTo(),
     *         or null if it is not found
     */
    public E find(E target) {
        return find(root, target);
    }

    private E find(Node<E> localRoot, E target) {
        if (localRoot == null) {
            return null;
        }
        int num = target.compareTo(localRoot.data);
        if (num < 0) {
            return find(localRoot.left, target);
        } else if (num > 0) {
            return find(localRoot.right, target);
        } else {
            return localRoot.data;
        }
    }

    /**
     * Determines whether an item is in the tree.
     * @param target The item being sought
     * @return true if it is in the tree, false otherwise
     */
    public boolean contains(E target) {
        return find(target) != null;
    }

    /** Prints every item in order, one per line, using an inorder traversal. */
    public void printOrderedData() {
        // TODO
    }
}
