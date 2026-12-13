// Group 3 - Phase 4 - Question 3 (Campus Parking) - Testing Code
package Parking;

import Parking.Lots.Lot;
import Parking.Vehicles.Car;
import Parking.Vehicles.Vehicle;
import Parking.server.ParkingSystem;
import Parking.waiting.WaitingList;

import java.util.Arrays;

public class ParkingTester {

    public static void main(String[] args) throws Exception {
        testLot();
        testWaitingList();
        testCampus();
    }

    // one lot with 2 student spaces and 1 general space
    private static void testLot() throws Exception {
        Lot lot = new Lot(Arrays.asList("StudentSpace", "StudentSpace", "GeneralSpace"));
        Vehicle first = new Car("LOT001", "student", false, false);
        Vehicle second = new Car("LOT002", "student", false, false);
        Vehicle faculty = new Car("LOT003", "faculty", false, false);

        check("student parks", true, lot.parkVehicle(first));
        check("not full yet", false, lot.isFull(second));
        check("second student parks", true, lot.parkVehicle(second));
        check("student section full", true, lot.isFull(second));
        check("no faculty spaces", false, lot.parkVehicle(faculty));
        check("general takes anyone", 2, lot.parkInSection(faculty, "general"));
        check("search finds car", "Vehicle found in space 1", lot.searchByPlate(second));

        lot.addOutgoing(first);
        lot.removeOutgoing();
        check("count after leaving", 2, lot.countParked());
        check("search after leaving", "Vehicle has not been found.", lot.searchByPlate(first));
    }

    // priority first, then whoever joined first
    private static void testWaitingList() {
        WaitingList list = new WaitingList();
        list.add(new Car("WAIT01", "visitor", false, false));
        list.add(new Car("WAIT02", "student", false, false));
        list.add(new Car("WAIT03", "student", false, false));
        list.add(new Car("WAIT04", "faculty", false, false));
        list.add(new Car("WAIT05", "student", false, true));

        check("handicapped goes first", 1, list.position(list.find("WAIT05")));
        check("faculty is second", 2, list.position(list.find("WAIT04")));
        check("tie goes to earlier car", 3, list.position(list.find("WAIT02")));

        // a student space opens: the first regular student gets it, and skipped cars stay in line
        String served = list.serve(1, v -> v.getDesignation().equals("student") && !v.isHandicapped()).get(0).getPlate();
        check("first car that fits", "WAIT02", served);
        check("skipped cars stay in line", 4, list.size());
    }

    // the whole system on a campus with one student space
    private static void testCampus() {
        ParkingSystem campus = new ParkingSystem();
        campus.loadDataset("", "lotId,spaceType\nLot1,StudentSpace");

        check("car parks", "parked", campus.park(0, "Car", "CAMP01", "student", false, false, "").status);
        check("same plate refused", "error", campus.park(0, "Car", "CAMP01", "student", false, false, "").status);
        check("campus is full", "full", campus.park(0, "Car", "CAMP02", "student", false, false, "").status);
        check("joins waiting list", "waiting", campus.joinWaiting("Car", "CAMP02", "student", false, false).status);
        check("car leaves", "left", campus.leave("CAMP01").status);
        check("waiting car got the space", "found", campus.search("CAMP02").status);
        campus.undo();
        check("undo puts it back in line", "waiting", campus.search("CAMP02").status);
        check("bad dataset refused", true, campus.loadDataset("wrong,columns", "").contains("error"));
    }

    private static void check(String name, Object expected, Object actual) {
        if (expected.equals(actual)) {
            System.out.println("PASS  " + name);
        } else {
            System.out.println("FAIL  " + name + " (expected " + expected + ", got " + actual + ")");
        }
    }
}
