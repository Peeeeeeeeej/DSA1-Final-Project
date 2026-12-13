// Group 3 - Phase 4 - Question 3 (Campus Parking) - Source Code
package Parking.waiting;

import Parking.Vehicles.Vehicle;

// One car on the waiting list. compareTo decides who gets a space first.
public class WaitingCar implements Comparable<WaitingCar> {

    private final Vehicle vehicle;
    private final long ticket; // goes up by one for every car that joins, so lower = waiting longer

    public WaitingCar(Vehicle vehicle, long ticket) {
        this.vehicle = vehicle;
        this.ticket = ticket;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public String getPlate() {
        return vehicle.getLicencePlate();
    }

    // lower number = served first
    public int getPriority() {
        if (vehicle.isHandicapped()) return 0;
        switch (vehicle.getDesignation()) {
            case "faculty": return 1;
            case "service": return 2;
            case "student": return 3;
            default:        return 4; // visitor
        }
    }

    // by priority, then by who has waited longest
    @Override
    public int compareTo(WaitingCar other) {
        if (getPriority() != other.getPriority()) {
            return Integer.compare(getPriority(), other.getPriority());
        }
        return Long.compare(ticket, other.ticket);
    }
}
