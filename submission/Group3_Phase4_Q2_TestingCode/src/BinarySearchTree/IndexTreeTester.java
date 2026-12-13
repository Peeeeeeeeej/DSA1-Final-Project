// Group 3 - Phase 4 - Question 2 (Index Tree) - Testing Code
package BinarySearchTree;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.PrintStream;
import java.io.PrintWriter;

/** Prints the index of input.txt, then PASS or FAIL for each check. */
public class IndexTreeTester {

    public static void main(String[] args) throws IOException {
        try {
            IndexTree tree = new IndexTree("input.txt");
            tree.printIndex();
        } catch (FileNotFoundException e) {
            System.out.println("Could not find input.txt");
        }

        System.out.println();
        runChecks();
    }

    private static void runChecks() throws IOException {
        // the tree by itself
        BinarySearchTree<String> tree = new BinarySearchTree<>();
        check("add new item", true, tree.add("dog"));
        check("add duplicate", false, tree.add("dog"));
        tree.add("cat");
        tree.add("fox");
        check("find item", "cat", tree.find("cat"));
        check("find missing item", null, tree.find("cow"));
        check("contains", true, tree.contains("fox"));

        // the index
        check("handout format", "happy (2): 1, 3", index("happy\n\nhappy"));
        check("same line listed once", "the (3): 1, 2", index("the the\nthe"));
        check("ignores case", "hello (2): 1", index("Hello hello"));
        check("alphabetical order", "ant (1): 1|bee (1): 1|cat (1): 1", index("cat ant bee"));
        check("tabs and extra spaces", "a (1): 1|b (1): 1", index("\ta   b "));
        check("empty file", "", index(""));
        check("ignores punctuation", "cat (3): 1", index("cat cat, cat."));
        check("skips numbers and symbols", "cat (1): 1", index("2026 -- cat"));

        try {
            new IndexTree("no_such_file.txt");
            check("missing file throws", true, false);
        } catch (FileNotFoundException e) {
            check("missing file throws", true, true);
        }
    }

    // Writes text to a temporary file, indexes it, and returns what
    // printIndex() printed, with | between the lines.
    private static String index(String text) throws IOException {
        File file = File.createTempFile("index", ".txt");
        PrintWriter writer = new PrintWriter(file);
        writer.print(text);
        writer.close();
        IndexTree tree = new IndexTree(file.getPath());
        file.delete();

        // catch the printed output so it can be checked
        PrintStream console = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        System.setOut(new PrintStream(output));
        tree.printIndex();
        System.setOut(console);
        return output.toString().trim().replaceAll("\\R", "|");
    }

    private static void check(String name, Object expected, Object actual) {
        if (String.valueOf(expected).equals(String.valueOf(actual))) {
            System.out.println("PASS  " + name);
        } else {
            System.out.println("FAIL  " + name + " (expected " + expected + ", got " + actual + ")");
        }
    }
}
