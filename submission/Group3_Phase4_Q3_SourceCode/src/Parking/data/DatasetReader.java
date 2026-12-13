// Group 3 - Phase 4 - Question 3 (Campus Parking) - Source Code
package Parking.data;

import Parking.Vehicles.Vehicle;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Reads the two CSV files ParkingDataCreator writes. Columns are found by their header name, so their
// order doesn't matter. Throws IllegalArgumentException with the line number if something is wrong.
public class DatasetReader {

    public static final int MAX_VEHICLES = 5000;
    public static final int MAX_LOTS = 10;       // the map has room for 10
    public static final int MAX_LOT_SIZE = 300;

    private static final List<String> SPACE_TYPES = Arrays.asList(
            "GeneralSpace", "FacultySpace", "StudentSpace", "VisitorSpace", "ServiceSpace", "HandicapSpace");

    // one row of vehicles.csv
    public static class VehicleRow {
        public String type, plate, designation;
        public boolean ev, handicapped;
    }

    public static List<VehicleRow> readVehicles(String csv) {
        Table t = new Table("Vehicles file", csv, "licencePlate", "type", "designation");
        List<VehicleRow> out = new ArrayList<>();
        Set<String> plates = new HashSet<>();
        while (t.next()) {
            VehicleRow v = new VehicleRow();
            v.type = oneOf(t, "type", Arrays.asList("Car", "Truck", "Motorcycle"));
            v.designation = oneOf(t, "designation", Arrays.asList("student", "faculty", "visitor", "service"));
            v.plate = t.get("licencePlate").toUpperCase();
            if (!v.plate.isEmpty()) { // blank = random plate
                if (!Vehicle.isValidPlate(v.plate)) throw t.error("plate \"" + v.plate + "\" must be 6 letters or numbers");
                if (!plates.add(v.plate)) throw t.error("plate " + v.plate + " is in the file twice");
            }
            v.ev = bool(t, "ev");
            v.handicapped = bool(t, "handicapped");
            out.add(v);
            if (out.size() > MAX_VEHICLES) throw t.error("too many vehicles (the limit is " + MAX_VEHICLES + ")");
        }
        if (out.isEmpty()) throw new IllegalArgumentException("Vehicles file: there are no vehicles in it.");
        return out;
    }

    // one list of space types per lot, in the order the lots appear in the file
    public static List<List<String>> readLots(String csv) {
        Table t = new Table("Lots file", csv, "lotId", "spaceType");
        Map<String, List<String>> lots = new LinkedHashMap<>();
        while (t.next()) {
            String id = t.get("lotId");
            if (id.isEmpty()) throw t.error("lotId is blank");
            List<String> spaces = lots.computeIfAbsent(id, k -> new ArrayList<>());
            spaces.add(oneOf(t, "spaceType", SPACE_TYPES));
            if (lots.size() > MAX_LOTS) throw t.error("too many lots (the map has room for " + MAX_LOTS + ")");
            if (spaces.size() > MAX_LOT_SIZE) throw t.error(id + " has more than " + MAX_LOT_SIZE + " spaces");
        }
        if (lots.isEmpty()) throw new IllegalArgumentException("Lots file: there are no spaces in it.");
        return new ArrayList<>(lots.values());
    }

    private static String oneOf(Table t, String column, List<String> allowed) {
        String value = t.get(column);
        for (String a : allowed) {
            if (a.equalsIgnoreCase(value)) return a;
        }
        throw t.error(column + " \"" + value + "\" should be one of " + String.join(", ", allowed));
    }

    // a missing column or blank value counts as false
    private static boolean bool(Table t, String column) {
        String value = t.get(column);
        if (value.equalsIgnoreCase("true")) return true;
        if (value.isEmpty() || value.equalsIgnoreCase("false")) return false;
        throw t.error(column + " \"" + value + "\" should be true or false");
    }

    // walks through a CSV one row at a time
    private static class Table {
        private final String name;
        private final String[] lines;
        private final Map<String, Integer> columns = new HashMap<>();
        private String[] row;
        private int line = 0; // index of the current line

        Table(String name, String csv, String... required) {
            this.name = name;
            if (csv.startsWith("\uFEFF")) csv = csv.substring(1); // Excel can put a hidden mark at the start
            lines = csv.split("\\R");
            String[] header = split(lines[0]);
            for (int i = 0; i < header.length; i++) columns.put(header[i].toLowerCase(), i);
            for (String r : required) {
                if (!columns.containsKey(r.toLowerCase())) {
                    throw new IllegalArgumentException(name + ": the first line needs a column named " + r + ".");
                }
            }
        }

        boolean next() {
            while (++line < lines.length) {
                if (lines[line].replace(",", "").trim().isEmpty()) continue; // blank line
                row = split(lines[line]);
                return true;
            }
            return false;
        }

        String get(String column) {
            Integer i = columns.get(column.toLowerCase());
            return i == null || i >= row.length ? "" : row[i];
        }

        IllegalArgumentException error(String problem) {
            return new IllegalArgumentException(name + ", line " + (line + 1) + ": " + problem + ".");
        }

        private static String[] split(String text) {
            String[] cells = text.split(",", -1);
            for (int i = 0; i < cells.length; i++) cells[i] = cells[i].replace("\"", "").trim();
            return cells;
        }
    }
}
