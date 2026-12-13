// Group 3 - Phase 4 - Question 2 (Index Tree) - Source Code
package BinarySearchTree;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.Scanner;
import java.util.StringTokenizer;

/** An index of the words in a text file and the lines they appear on. */
public class IndexTree {

    private BinarySearchTree<Word> index;

    /**
     * Builds an index of every word in a text file.
     * @param filename The name of the text file
     * @throws FileNotFoundException if the file cannot be opened
     */
    public IndexTree(String filename) throws FileNotFoundException {
        index = new BinarySearchTree<Word>();
        Scanner scanner = new Scanner(new File(filename));
        int lineNumber = 1;

        while (scanner.hasNextLine()) {
            // break the line into words, separated by spaces or tabs
            StringTokenizer words = new StringTokenizer(scanner.nextLine());
            while (words.hasMoreTokens()) {
                String word = lettersOnly(words.nextToken().toLowerCase());
                // skip anything with no letters, like "2026" or "--"
                if (!word.isEmpty()) {
                    addRecord(word, lineNumber);
                }
            }
            lineNumber++;
        }
        scanner.close();
    }

    // returns the word with everything except letters removed
    private String lettersOnly(String word) {
        final String alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            // indexOf gives -1 when c is not in the alphabet
            if (alphabet.indexOf(c) != -1) {
                out.append(c);
            }
        }
        return out.toString();
    }

    /**
     * Records one occurrence of a word, adding the word if it is new.
     * @param w The word
     * @param line The line number it was found on
     */
    public void addRecord(String w, int line) {
        // the tree compares Words, so make one to search with
        Word temp = new Word(w, line);
        Word found = index.find(temp);

        if (found == null) {
            index.add(temp);
        }
        else {
            // update the Word that is already in the tree, not temp
            found.addOccurrence(line);
        }
    }

    /** Prints the index in alphabetical order, one word per line. */
    public void printIndex() {
        index.printOrderedData();
    }

    /** One unique word, how many times it occurs, and the lines it is on. */
    private static class Word implements Comparable<Word> {
        private String w;
        private int count;
        private ArrayList<Integer> lines;

        /**
         * Constructs a Word for its first occurrence.
         * @param w The word
         * @param line The line number it was found on
         */
        public Word(String w, int line) {
            this.w = w;
            count = 1;
            lines = new ArrayList<>();
            lines.add(line);
        }

        /**
         * Counts another occurrence. The line is only stored if it is new.
         * @param line The line number it was found on
         */
        public void addOccurrence(int line) {
            if (!lines.contains(line)) {
                lines.add(line);
            }
            count++; // counts every occurrence, even on the same line
        }

        /**
         * Compares two words alphabetically.
         * @param o The other word
         * @return negative, zero or positive if this word comes before,
         *         is the same as, or comes after the other word
         */
        @Override
        public int compareTo(Word o) {
            return w.compareTo(o.w);
        }

        /**
         * Returns the word in the form "happy (5): 1, 5, 15, 20".
         * @return The word, its count and its line numbers
         */
        @Override
        public String toString() {
            StringBuilder out = new StringBuilder(w + " (" + count + "): ");
            for (int i = 0; i < lines.size(); i++) {
                // no comma before the first line number
                if (i > 0) {
                    out.append(", ");
                }
                out.append(lines.get(i));
            }
            return out.toString();
        }
    }
}
