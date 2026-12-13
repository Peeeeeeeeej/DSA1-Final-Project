// Group 3 - Phase 4 - Question 1 (Circular Linked List) - Source Code
package CircularLinkedList;

import java.util.Iterator;
import java.util.NoSuchElementException;

public class CircularList<E> implements Iterable<E> {

    private Node current;
    private int size;

    public CircularList() {
        current = null;
        size = 0;
    }

    public void add(E item) {
        if (size == 0){
            current = new Node(item);
            current.next = current;
            size++;
        }
        else{
            Node temp = new Node(item);
            temp.next = current.next;
            current.next = temp;
            current = temp;
            size++;
        }

    }

    public E get() {
        if (size == 0) {
            return null;
        }
        else{
            return current.data;
        }
    }

    public int size() {
        return size;
    }

    @Override
    public Iterator<E> iterator() {
        return new CircIterator();
    }

    private class Node {
        E data;
        Node next;

        Node(E item) {
            data = item;
        }
    }

    private class CircIterator implements Iterator<E> {
        Node next;          // node that next() will return
        Node previous;      // node before the one remove() would delete
        boolean nextCalled; // true if remove() is allowed

        CircIterator() {
            if (size != 0) {
                previous = current;
                next = current.next;
            }
            nextCalled = false;
        }

        @Override
        public boolean hasNext() {
            return size != 0;
        }

        @Override
        public E next() {
            if (size == 0) {
                throw new NoSuchElementException("The list is empty");
            }
            E item = next.data;
            if (nextCalled) {
                previous = previous.next;
            }
            next = next.next;
            nextCalled = true;
            return item;
        }

        @Override
        public void remove() {
            if (!nextCalled) {
                throw new IllegalStateException("Call next() before remove()");
            }
            if (size == 1) {
                // removing the only node leaves an empty list
                current = null;
                next = null;
                previous = null;
            }
            else {
                // if current is being removed, back it up one node
                if (previous.next == current) {
                    current = previous;
                }
                previous.next = next;
            }
            size--;
            nextCalled = false;
        }
    }
}
