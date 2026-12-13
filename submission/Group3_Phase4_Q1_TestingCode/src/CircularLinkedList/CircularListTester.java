// Group 3 - Phase 4 - Question 1 (Circular Linked List) - Testing Code
package CircularLinkedList;

import java.util.Iterator;

public class CircularListTester {

    public static void main(String[] args) {
        CircularList<String> list = new CircularList<>();
        check("empty size", 0, list.size());
        check("empty hasNext", false, list.iterator().hasNext());

        list.add("abc");
        list.add("def");
        list.add("ghi");
        check("size after adds", 3, list.size());
        check("get returns newest", "ghi", list.get());

        // go around the ring and back to the start
        Iterator<String> it = list.iterator();
        check("next 1", "abc", it.next());
        check("next 2", "def", it.next());
        check("next 3", "ghi", it.next());
        check("wraps around", "abc", it.next());

        // remove a regular node
        it.remove();
        check("size after remove", 2, list.size());
        check("skips removed node", "def", it.next());

        // remove twice in a row is not allowed
        it.remove();
        try {
            it.remove();
            check("second remove throws", true, false);
        } catch (IllegalStateException e) {
            check("second remove throws", true, true);
        }

        // remove the current node
        list.add("xyz");
        it = list.iterator();
        it.next();
        it.next();
        it.remove();
        check("current moves back", "ghi", list.get());

        // remove the last node
        it.next();
        it.remove();
        check("empty again", 0, list.size());
        check("hasNext is false again", false, it.hasNext());
    }

    private static void check(String name, Object expected, Object actual) {
        if (expected.equals(actual)) {
            System.out.println("PASS  " + name);
        } else {
            System.out.println("FAIL  " + name + " (expected " + expected + ", got " + actual + ")");
        }
    }
}
