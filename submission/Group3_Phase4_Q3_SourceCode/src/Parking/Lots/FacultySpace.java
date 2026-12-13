// Group 3 - Phase 4 - Question 3 (Campus Parking) - Source Code
package Parking.Lots;

import Parking.Vehicles.Vehicle;

public class FacultySpace extends Space {
    
    public FacultySpace() {}

    @Override
    public boolean parkVehicle(Vehicle vehicle) {
        if (!"faculty".equals(vehicle.getDesignation()) || isFull) {
            return false;
        } else {
            this.isFull = true;
            this.filledBy = vehicle;
            return true;
        }
        
    }

}
