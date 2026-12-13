package BinarySearchTree;

import java.io.FileNotFoundException;

public class IndexTreeTester {

    public static void main(String[] args) {
        try {
            IndexTree tree = new IndexTree("input.txt");
            tree.printIndex();
        } catch (FileNotFoundException e) {
            System.out.println("Could not find input.txt");
        }
    }
}
