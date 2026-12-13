package BinarySearchTree;

/** A binary tree that stores type E objects. (From Lab 7.) */
public class BinaryTree<E> {

    /** One node in the tree. */
    protected static class Node<E> {
        public E data;
        public Node<E> left;
        public Node<E> right;

        /**
         * Constructs a node with the given data and no children.
         * @param data The data to store in this node
         */
        public Node(E data) {
            this.data = data;
        }
    }

    /** The root of the binary tree. */
    protected Node<E> root;

    /** Constructs an empty tree. */
    public BinaryTree() {
        root = null;
    }
}
