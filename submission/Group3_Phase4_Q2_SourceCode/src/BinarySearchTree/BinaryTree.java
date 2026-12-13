// Group 3 - Phase 4 - Question 2 (Index Tree) - Source Code
package BinarySearchTree;

/**
 * Class for a binary tree that stores type E objects.
 **/
public class BinaryTree<E> {

    /** Class to encapsulate a tree node. */
    protected static class Node<E>{
        // Data Fields

        /** The information stored in this node. */
        public E data;
        /** Reference to the left child. */
        public Node<E> left;
        /** Reference to the right child. */
        public Node<E> right;

        // Constructors
        /**
         * Construct a node with given data and no children.
         * @param data The data to store in this node
         */
        public Node(E data) {
            this.data = data;
            this.left = null;
            this.right = null;
        }
    }
    // Data Field
    /** The root of the binary tree */
    protected Node<E> root;

    /** Construct an empty BinaryTree */
    public BinaryTree() {
        root = null;
    }
}
