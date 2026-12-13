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
                addRecord(words.nextToken().toLowerCase(), lineNumber);
            }
            lineNumber++;
        }
        scanner.close();
    }

    /**
     * Records one occurrence of a word, adding the word if it is new.
     * @param w The word
     * @param line The line number it was found on
     */
    public void addRecord(String w, int line) {
        // TODO
    }

    /** Prints the index in alphabetical order, one word per line. */
    public void printIndex() {
        // TODO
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
            // TODO
        }

        /**
         * Counts another occurrence. The line is only stored if it is new.
         * @param line The line number it was found on
         */
        public void addOccurrence(int line) {
            // TODO
        }

        /**
         * Compares two words alphabetically.
         * @param o The other word
         * @return negative, zero or positive if this word comes before,
         *         is the same as, or comes after the other word
         */
        @Override
        public int compareTo(Word o) {
            return 0; // TODO
        }

        /**
         * Returns the word in the form "happy (5): 1, 5, 15, 20".
         * @return The word, its count and its line numbers
         */
        @Override
        public String toString() {
            return ""; // TODO
        }
    }
}
