// Group 3 - Phase 4 - Question 3 (Campus Parking) - Source Code
package Parking.waiting;

import Parking.Vehicles.Vehicle;

import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.Predicate;

// Cars waiting for a space when campus is full.
// A PriorityQueue is a heap: the next car is always on top, and adding or removing it is O(log n).
// A plain Queue would only know arrival order, and a sorted ArrayList would be O(n) to add to.
public class WaitingList {

    private final PriorityQueue<WaitingCar> heap = new PriorityQueue<>();
    private long nextTicket = 1;

    // O(log n)
    public WaitingCar add(Vehicle v) {
        WaitingCar car = new WaitingCar(v, nextTicket++);
        heap.offer(car);
        return car;
    }

    // puts a car back with its old ticket, so it keeps its place in line (used by undo)
    public void putBack(WaitingCar car) {
        heap.offer(car);
    }

    // Offers open spaces to the waiting cars in priority order and returns the cars that parked.
    // tryPark parks a car and returns true, or returns false if no open space fits it.
    // The first car might not be allowed in the open space (a visitor can't use a student space),
    // so cars that don't fit are set aside and put back with the same ticket.
    // O(log n) when the first car fits, O(n log n) if every car has to be checked.
    public List<WaitingCar> serve(int openSpaces, Predicate<Vehicle> tryPark) {
        List<WaitingCar> parked = new ArrayList<>();
        List<WaitingCar> skipped = new ArrayList<>();
        while (parked.size() < openSpaces && !heap.isEmpty()) {
            WaitingCar car = heap.poll();
            if (tryPark.test(car.getVehicle())) {
                parked.add(car);
            } else {
                skipped.add(car);
            }
        }
        heap.addAll(skipped);
        return parked;
    }

    // O(n): a heap is only ordered from the top, so finding one plate means checking every car
    public WaitingCar find(String plate) {
        for (WaitingCar car : heap) {
            if (car.getPlate().equals(plate)) return car;
        }
        return null;
    }

    // takes a car off the list; returns it, or null if it wasn't waiting. O(n)
    public WaitingCar remove(String plate) {
        WaitingCar car = find(plate);
        if (car != null) heap.remove(car);
        return car;
    }

    // 1 = next in line. O(n)
    public int position(WaitingCar car) {
        int ahead = 0;
        for (WaitingCar other : heap) {
            if (other.compareTo(car) < 0) ahead++;
        }
        return ahead + 1;
    }

    // every waiting car, first in line first. Empties a copy of the heap, so O(n log n)
    public List<WaitingCar> inOrder() {
        PriorityQueue<WaitingCar> copy = new PriorityQueue<>(heap);
        List<WaitingCar> order = new ArrayList<>(copy.size());
        while (!copy.isEmpty()) {
            order.add(copy.poll());
        }
        return order;
    }

    public int size() {
        return heap.size();
    }

    public void clear() {
        heap.clear();
    }
}
