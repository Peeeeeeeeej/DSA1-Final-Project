package Parking.server;

import Parking.Lots.Lot;
import Parking.Lots.Space;
import Parking.Vehicles.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

// The Simulation tab. It has its own 8 lots (separate from the Map tab) and runs every car
// through the team's Lot methods: addIncoming -> removeIncoming -> parkVehicle, isFull,
// parkInSection for overflow, addOutgoing -> removeOutgoing, and searchByPlate.
//
// Every action also returns a "trace": the lines of Lot.java that ran, each with a plain-English
// caption, so the page can walk through the real code one line at a time. Line numbers are found
// by reading Lot.java itself, so they stay right if someone edits that file.
public class Simulation {

    private static final String[] METHODS = {
            "addIncoming", "removeIncoming", "isFull", "parkVehicle", "parkInSection",
            "addOutgoing", "removeOutgoing", "searchByPlate"};
    private static final int MAX_REDIRECTS = 3;

    private final Random random = new Random();
    private List<Lot> lots;
    // the same cars, in the same order, as each Lot's own incoming / outgoing queues
    // (Lot keeps its queues private, so the sim keeps a copy to show them on the page)
    private List<LinkedList<Vehicle>> incomingView;
    private List<LinkedList<Vehicle>> outgoingView;

    private final Map<String, Vehicle> driving = new HashMap<>();  // created, on the road, in no queue yet
    private final Map<String, Vehicle> parkedCars = new HashMap<>();
    private final Map<String, Integer> lotOf = new HashMap<>();     // plate -> lot (queued or parked)
    private final Map<String, Integer> redirects = new HashMap<>(); // plate -> times sent to another lot
    private final Set<String> ourPlates = new HashSet<>();          // plates this sim reserved

    private int arrived, parkedEvents, redirected, turnedAway, left, searches, overflow;
    private int lastChecked = 0;
    private String lastCheckedWhat = "";

    // Lot.java source, for showing the code
    private final List<String> source = new ArrayList<>();
    private final Map<String, int[]> methodRange = new LinkedHashMap<>(); // name -> {first, last} (0-based)

    public Simulation(Path lotJava) {
        loadSource(lotJava);
        reset(0);
    }

    // ---------- reading Lot.java ----------

    private void loadSource(Path lotJava) {
        try {
            if (lotJava != null && Files.isRegularFile(lotJava)) {
                source.addAll(Files.readAllLines(lotJava, StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            System.out.println("Simulation: couldn't read " + lotJava + " (" + e.getMessage() + ")");
        }
        for (String name : METHODS) {
            Pattern header = Pattern.compile("^\\s*public\\b.*\\b" + name + "\\s*\\(");
            for (int i = 0; i < source.size(); i++) {
                if (!header.matcher(source.get(i)).find()) continue;
                int depth = 0;
                boolean opened = false;
                int end = i;
                for (int j = i; j < source.size(); j++) {
                    for (char c : source.get(j).toCharArray()) {
                        if (c == '{') { depth++; opened = true; }
                        if (c == '}') depth--;
                    }
                    if (opened && depth <= 0) { end = j; break; }
                }
                methodRange.put(name, new int[]{i, end});
                break;
            }
        }
    }

    // 1-based line in Lot.java holding 'snippet' inside 'method', searching from line 'from' (0-based) on.
    // "$last:" before the snippet means its last match in the method. -1 if Lot.java couldn't be read.
    private int findLine(String method, String snippet, int from) {
        int[] r = methodRange.get(method);
        if (r == null) return -1;
        if (snippet.startsWith("$last:")) {
            String s = snippet.substring(6);
            for (int i = r[1]; i >= r[0]; i--) if (source.get(i).contains(s)) return i + 1;
            return r[0] + 1;
        }
        int start = Math.max(r[0], from);
        for (int i = start; i <= r[1]; i++) if (source.get(i).contains(snippet)) return i + 1;
        for (int i = r[0]; i < start; i++) if (source.get(i).contains(snippet)) return i + 1;
        return r[0] + 1; // not found (code changed): point at the method itself
    }

    public synchronized String sourceJson() {
        StringBuilder sb = new StringBuilder("{\"file\":\"Lot.java\",\"methods\":{");
        int n = 0;
        for (Map.Entry<String, int[]> e : methodRange.entrySet()) {
            if (n++ > 0) sb.append(',');
            int[] r = e.getValue();
            sb.append(Json.str(e.getKey())).append(":{\"start\":").append(r[0] + 1).append(",\"lines\":[");
            for (int i = r[0]; i <= r[1]; i++) {
                if (i > r[0]) sb.append(',');
                sb.append(Json.str(source.get(i)));
            }
            sb.append("]}");
        }
        return sb.append("}}").toString();
    }

    // ---------- traces ----------

    private class Trace {
        private final StringBuilder sb = new StringBuilder("[");
        private int count = 0;
        private String lastMethod = null;
        private int lastLine = -1;

        // a line of Lot.java that ran
        void step(String method, String snippet, String caption) {
            int line = findLine(method, snippet, method.equals(lastMethod) ? lastLine - 1 : -1);
            add(method, line, caption);
            lastMethod = method;
            lastLine = line;
        }

        // something the simulation itself decided (no Lot.java line)
        void note(String caption) {
            add(null, -1, caption);
            lastMethod = null;
        }

        private void add(String method, int line, String caption) {
            if (count++ > 0) sb.append(',');
            sb.append("{\"m\":").append(Json.str(method)).append(",\"line\":").append(line)
              .append(",\"text\":").append(Json.str(caption)).append('}');
        }

        String json() { return sb.toString() + "]"; }
    }

    // ---------- helpers ----------

    private static String group(Vehicle v) {
        return v.isHandicapped() ? "handicap" : v.getDesignation();
    }

    private static String cap(String s) {
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String spaceClass(String section) {
        return section.equals("general") ? "Space" : cap(section) + "Space";
    }

    private static int filled(Lot lot, String section) {
        return lot.totalSpaces(section) - lot.openSpaces(section);
    }

    private ArrayList<Space> sectionList(Lot lot, String section) {
        switch (section) {
            case "handicap": return lot.getHandicapSpaces();
            case "faculty":  return lot.getFacultySpaces();
            case "service":  return lot.getServiceSpaces();
            case "visitor":  return lot.getVisitorSpaces();
            default:         return lot.getStudentSpaces();
        }
    }

    private static int spaceOf(Lot lot, Vehicle v) {
        List<Space> spaces = lot.getSpaces();
        for (int i = 0; i < spaces.size(); i++) if (spaces.get(i).getFilledBy() == v) return i;
        return -1;
    }

    private Vehicle makeVehicle(String type, String designation, boolean ev, boolean handicapped) {
        switch (type) {
            case "Truck":      return new Truck("", designation, ev, handicapped);
            case "Motorcycle": return new Motorcycle("", designation, ev, handicapped);
            default:           return new Car("", designation, ev, handicapped);
        }
    }

    private String randomType() {
        int roll = random.nextInt(100);
        return roll < 75 ? "Car" : roll < 90 ? "Truck" : "Motorcycle";
    }

    // random lot, bigger lots picked more often
    private int pickLot() {
        int total = 0;
        for (int s : ParkingSystem.LOT_SIZES) total += s;
        int roll = random.nextInt(total);
        for (int i = 0; i < ParkingSystem.LOT_SIZES.length; i++) {
            roll -= ParkingSystem.LOT_SIZES[i];
            if (roll < 0) return i;
        }
        return 0;
    }

    // spaces this car could still use in a lot: its own section, plus designation (if handicapped), plus general
    private int roomFor(Lot lot, Vehicle v) {
        int open = lot.openSpaces(group(v)) + lot.openSpaces("general");
        if (v.isHandicapped()) open += lot.openSpaces(v.getDesignation());
        return open;
    }

    private static String vehicleJson(Vehicle v) {
        return "{\"plate\":" + Json.str(v.getLicencePlate())
                + ",\"type\":" + Json.str(v.getClass().getSimpleName())
                + ",\"designation\":" + Json.str(v.getDesignation())
                + ",\"ev\":" + v.isEv()
                + ",\"handicapped\":" + v.isHandicapped() + "}";
    }

    // ---------- actions (one per request from the page) ----------

    // a new car appears at a campus entrance and picks a lot to drive to
    public synchronized String arrive(String designation, boolean allowHandicapped) {
        if (!Vehicle.isValidDesignation(designation)) designation = Vehicle.randomDesignation();
        Vehicle v = makeVehicle(randomType(), designation, Vehicle.randomEv(), allowHandicapped && Vehicle.randomHandicapped());
        String plate = v.getLicencePlate();
        ourPlates.add(plate);
        driving.put(plate, v);
        arrived++;
        int lot = pickLot();
        Trace t = new Trace();
        t.note("A new " + v.getClass().getSimpleName() + " arrives: new " + v.getClass().getSimpleName()
                + "(plate, \"" + designation + "\", ev, handicapped) gives it plate " + plate
                + (v.isHandicapped() ? ", handicapped" : "") + (v.isEv() ? ", electric" : "")
                + ". It heads for Lot " + (lot + 1) + ".");
        return "{\"status\":\"arrived\",\"car\":" + vehicleJson(v) + ",\"lot\":" + lot
                + ",\"trace\":" + t.json() + ",\"summary\":" + summaryJson() + "}";
    }

    // the car reached the lot's gate: it joins that lot's incoming queue
    public synchronized String enqueue(String plate, int lotIdx) {
        Vehicle v = driving.remove(plate);
        if (v == null || lotIdx < 0 || lotIdx >= lots.size()) return error("That car isn't on the road.");
        lots.get(lotIdx).addIncoming(v);
        incomingView.get(lotIdx).add(v);
        lotOf.put(plate, lotIdx);
        int pos = incomingView.get(lotIdx).size();
        Trace t = new Trace();
        t.step("addIncoming", "incoming.offer(v);", plate + " reaches Lot " + (lotIdx + 1)
                + "'s gate. offer(v) adds it to the back of the incoming queue (position " + pos + " of " + pos + ").");
        return "{\"status\":\"queued\",\"plate\":" + Json.str(plate) + ",\"lot\":" + lotIdx + ",\"position\":" + pos
                + ",\"trace\":" + t.json() + ",\"summary\":" + summaryJson() + "}";
    }

    // the car at the front of a lot's incoming queue is let in (or sent elsewhere)
    public synchronized String process(int lotIdx) {
        if (lotIdx < 0 || lotIdx >= lots.size() || incomingView.get(lotIdx).isEmpty()) {
            return "{\"status\":\"empty\",\"lot\":" + lotIdx + "}";
        }
        Lot lot = lots.get(lotIdx);
        Vehicle v = incomingView.get(lotIdx).peekFirst();
        String plate = v.getLicencePlate();
        String sec = group(v);
        String lotName = "Lot " + (lotIdx + 1);
        Trace t = new Trace();

        // isFull(v)
        t.step("isFull", "String section =", "isFull(" + plate + "): handicapped? "
                + (v.isHandicapped() ? "yes, so section = \"handicap\"" : "no, so section = \"" + sec + "\" (its designation)"));
        boolean full = lot.isFull(v);
        int f0 = filled(lot, sec), n = lot.totalSpaces(sec);
        t.step("isFull", "return filled" + cap(sec) + " >= n" + cap(sec) + "Spaces", "filled" + cap(sec) + " (" + f0
                + ") >= n" + cap(sec) + "Spaces (" + n + ")? " + full
                + (full ? ". The " + sec + " section is full (O(1), just two counters)."
                        : ". There's room, found in O(1) with two counters."));

        // removeIncoming -> parkVehicle (runs either way: the car is at the front of the real queue)
        t.step("removeIncoming", "Vehicle v = incoming.peek();", "removeIncoming(): peek() looks at the front of "
                + lotName + "'s queue: " + plate + "." + (full ? " The section is full, but it still has to leave the queue." : ""));
        t.step("removeIncoming", "parkVehicle(incoming.poll());", "poll() takes " + plate
                + " off the queue (O(1), it's a LinkedList) and passes it to parkVehicle.");

        ArrayList<Space> list = sectionList(lot, sec);
        int firstEmpty = -1;
        for (int i = 0; i < list.size(); i++) if (list.get(i).getFilledBy() == null) { firstEmpty = i; break; }

        int before = lot.countParked();
        try {
            lot.removeIncoming();
        } catch (Exception e) {
            return error(e.getMessage());
        }
        incomingView.get(lotIdx).pollFirst();
        boolean ok = lot.countParked() > before;

        String var = sec + "Lot";
        t.step("parkVehicle", "if (v.isHandicapped())", v.isHandicapped()
                ? "parkVehicle: the car is handicapped, so it only looks at handicap spaces."
                : "parkVehicle: not handicapped, so it picks spaces by designation.");
        if (!v.isHandicapped()) {
            t.step("parkVehicle", "switch (desig)", "switch on the designation: \"" + sec + "\".");
            t.step("parkVehicle", "case \"" + sec + "\":", "case \"" + sec + "\" runs.");
        }
        t.step("parkVehicle", "ArrayList<Space> " + var + " =", "get" + cap(sec) + "Spaces() scans all "
                + lot.getSize() + " spaces in the lot and returns a list of the " + list.size() + " " + sec + " spaces.");
        String loopLine = var + ".get(spaceIdx).getFilledBy()==null";
        int checked = ok ? firstEmpty + 1 : list.size();
        int shown = 0;
        for (int i = 0; i < checked - (ok ? 1 : 0) && shown < 3; i++, shown++) {
            Vehicle in = list.get(i).getFilledBy();
            t.step("parkVehicle", loopLine, "spaceIdx = " + i + ": taken by " + (in == null ? "?" : in.getLicencePlate()) + ", keep looking.");
        }
        int takenCount = checked - (ok ? 1 : 0);
        if (takenCount > shown) {
            t.step("parkVehicle", loopLine, takenCount - shown == 1
                    ? "spaceIdx = " + shown + ": taken too."
                    : "spaceIdx = " + shown + " to " + (takenCount - 1) + ": all taken too (" + (takenCount - shown) + " more checks).");
        }
        int space = -1;
        if (ok) {
            space = spaceOf(lot, v);
            t.step("parkVehicle", loopLine, "spaceIdx = " + firstEmpty + ": empty! (checked " + checked + " of "
                    + list.size() + " " + sec + " spaces)");
            t.step("parkVehicle", var + ".get(spaceIdx).parkVehicle(v)", spaceClass(sec) + ".parkVehicle(v) checks the car is allowed and fills the space.");
            t.step("parkVehicle", "filled" + cap(sec) + "++;", "filled" + cap(sec) + " goes from " + f0 + " to " + (f0 + 1) + ".");
            t.step("parkVehicle", "return true;", "Returns true: " + plate + " is parked in " + lotName + ", space " + space + ".");
            lastChecked = lot.getSize() + checked;
            lastCheckedWhat = "parkVehicle: " + lot.getSize() + " to build the list + " + checked + " in the loop";
            return parkedJson(v, lotIdx, space, sec, false, t);
        }
        t.step("parkVehicle", list.isEmpty() ? "$last:return false;" : loopLine, list.isEmpty()
                ? "This lot has no " + sec + " spaces at all."
                : "Checked all " + list.size() + " " + sec + " spaces: none are empty.");
        t.step("parkVehicle", "$last:return false;", "parkVehicle returns false. " + plate + " is out of the queue but not parked.");
        lastChecked = lot.getSize() + list.size();
        lastCheckedWhat = "parkVehicle: " + lot.getSize() + " to build the list + " + list.size() + " in the loop";

        // overflow: handicapped cars try their designation's section, then everyone tries general
        List<String> order = new ArrayList<>();
        if (v.isHandicapped()) order.add(v.getDesignation());
        order.add("general");
        for (String s : order) {
            int open = lot.openSpaces(s), total = lot.totalSpaces(s);
            t.step("parkInSection", "if (isSectionFull(section))", "Overflow: parkInSection(" + plate + ", \"" + s + "\"). "
                    + open + " of " + total + " " + s + " spaces are open (O(1) counters).");
            if (open <= 0) {
                t.step("parkInSection", "return -1;", "The " + s + " section is full too, so it returns -1 right away.");
                continue;
            }
            int fs = filled(lot, s);
            int idx = lot.parkInSection(v, s);
            if (idx < 0) continue;
            t.step("parkInSection", "if (space.getFilledBy() == null && sectionOf(space)", "Scans the lot from space 0: space "
                    + idx + " is the first empty " + s + " space (checked " + (idx + 1) + " spaces).");
            t.step("parkInSection", "filled" + cap(s) + "++", "filled" + cap(s) + " goes from " + fs + " to " + (fs + 1) + ".");
            t.step("parkInSection", "return spaceIdx;", "Returns " + idx + ": " + plate + " is parked in a " + s + " space.");
            lastChecked += idx + 1;
            lastCheckedWhat += " + " + (idx + 1) + " in parkInSection";
            overflow++;
            return parkedJson(v, lotIdx, idx, s, true, t);
        }

        // no room here: send it to the lot with the most room for it, or turn it away
        lotOf.remove(plate);
        int hops = redirects.getOrDefault(plate, 0);
        int best = -1, bestOpen = 0;
        for (int i = 0; i < lots.size(); i++) {
            int open = roomFor(lots.get(i), v);
            if (i != lotIdx && open > bestOpen) { best = i; bestOpen = open; }
        }
        if (best >= 0 && hops < MAX_REDIRECTS) {
            redirects.put(plate, hops + 1);
            driving.put(plate, v);
            redirected++;
            t.note("No room for " + plate + " in " + lotName + ". The counters show Lot " + (best + 1) + " has "
                    + bestOpen + " spaces it can use, so it drives there and joins that queue.");
            return "{\"status\":\"redirect\",\"plate\":" + Json.str(plate) + ",\"lot\":" + lotIdx + ",\"toLot\":" + best
                    + ",\"trace\":" + t.json() + ",\"summary\":" + summaryJson() + "}";
        }
        redirects.remove(plate);
        Vehicle.releasePlate(plate);
        ourPlates.remove(plate);
        turnedAway++;
        t.note(best < 0 ? "Every lot on campus is full for " + plate + ", so it is turned away and leaves campus."
                : plate + " has already been sent to " + MAX_REDIRECTS + " other lots, so it gives up and leaves campus.");
        return "{\"status\":\"turnedAway\",\"plate\":" + Json.str(plate) + ",\"lot\":" + lotIdx
                + ",\"trace\":" + t.json() + ",\"summary\":" + summaryJson() + "}";
    }

    private String parkedJson(Vehicle v, int lotIdx, int space, String section, boolean overflowed, Trace t) {
        String plate = v.getLicencePlate();
        parkedCars.put(plate, v);
        lotOf.put(plate, lotIdx);
        redirects.remove(plate);
        parkedEvents++;
        return "{\"status\":\"parked\",\"plate\":" + Json.str(plate) + ",\"lot\":" + lotIdx + ",\"space\":" + space
                + ",\"section\":" + Json.str(section) + ",\"overflow\":" + overflowed
                + ",\"trace\":" + t.json() + ",\"summary\":" + summaryJson() + "}";
    }

    // a parked car's stay is over: it joins its lot's outgoing queue
    public synchronized String exitRequest(String plate) {
        Vehicle v = parkedCars.get(plate);
        if (v == null) return error("That car isn't parked.");
        int lotIdx = lotOf.get(plate);
        for (Vehicle w : outgoingView.get(lotIdx)) if (w == v) return error("Already leaving.");
        lots.get(lotIdx).addOutgoing(v);
        outgoingView.get(lotIdx).add(v);
        int pos = outgoingView.get(lotIdx).size();
        Trace t = new Trace();
        t.step("addOutgoing", "outgoing.offer(v);", plate + "'s stay is over. offer(v) adds it to the back of Lot "
                + (lotIdx + 1) + "'s outgoing queue (position " + pos + " of " + pos + ").");
        return "{\"status\":\"exitQueued\",\"plate\":" + Json.str(plate) + ",\"lot\":" + lotIdx + ",\"position\":" + pos
                + ",\"trace\":" + t.json() + ",\"summary\":" + summaryJson() + "}";
    }

    // the car at the front of a lot's outgoing queue leaves, freeing its space
    public synchronized String processExit(int lotIdx) {
        if (lotIdx < 0 || lotIdx >= lots.size() || outgoingView.get(lotIdx).isEmpty()) {
            return "{\"status\":\"empty\",\"lot\":" + lotIdx + "}";
        }
        Lot lot = lots.get(lotIdx);
        Vehicle v = outgoingView.get(lotIdx).peekFirst();
        String plate = v.getLicencePlate();
        int space = spaceOf(lot, v);
        String sec = space >= 0 ? Lot.sectionOf(lot.getSpaces().get(space)) : "general";
        int f0 = filled(lot, sec);
        try {
            lot.removeOutgoing();
        } catch (Exception e) {
            return error(e.getMessage());
        }
        outgoingView.get(lotIdx).pollFirst();

        Trace t = new Trace();
        t.step("removeOutgoing", "Vehicle v = outgoing.poll();", "removeOutgoing(): poll() takes " + plate
                + " off the front of Lot " + (lotIdx + 1) + "'s outgoing queue.");
        String loopLine = "if (lotList.get(vIdx).getFilledBy()==v)";
        int shown = 0;
        for (int i = 0; i < space && shown < 2; i++, shown++) {
            t.step("removeOutgoing", loopLine, "vIdx = " + i + ": not " + plate + ", keep looking.");
        }
        if (space > shown) {
            t.step("removeOutgoing", loopLine, space - shown == 1
                    ? "vIdx = " + shown + ": not this car either."
                    : "vIdx = " + shown + " to " + (space - 1) + ": not this car either (" + (space - shown) + " more checks).");
        }
        t.step("removeOutgoing", loopLine, "vIdx = " + space + ": found " + plate + " (checked " + (space + 1) + " of "
                + lot.getSize() + " spaces).");
        t.step("removeOutgoing", "filled" + cap(sec) + "--;", "It was in a " + sec + " space, so filled" + cap(sec)
                + " goes from " + f0 + " to " + (f0 - 1) + ".");
        t.step("removeOutgoing", "lotList.set(vIdx, new " + spaceClass(sec) + "());", "Space " + space
                + " is replaced with an empty " + spaceClass(sec) + ", the same type it was.");
        t.step("removeOutgoing", "break;", "Plates are unique, so the loop stops early.");
        t.step("removeOutgoing", "return v.getDesignation();", plate + " drives off campus.");
        lastChecked = space + 1;
        lastCheckedWhat = "removeOutgoing loop";

        parkedCars.remove(plate);
        lotOf.remove(plate);
        Vehicle.releasePlate(plate);
        ourPlates.remove(plate);
        left++;
        return "{\"status\":\"left\",\"plate\":" + Json.str(plate) + ",\"lot\":" + lotIdx + ",\"space\":" + space
                + ",\"trace\":" + t.json() + ",\"summary\":" + summaryJson() + "}";
    }

    // looks up a random parked car with the team's searchByPlate
    public synchronized String search() {
        if (parkedCars.isEmpty()) return error("No cars are parked yet.");
        List<String> plates = new ArrayList<>(parkedCars.keySet());
        String plate = plates.get(random.nextInt(plates.size()));
        Vehicle v = parkedCars.get(plate);
        int lotIdx = lotOf.get(plate);
        Lot lot = lots.get(lotIdx);
        String result = lot.searchByPlate(v);
        int space = spaceOf(lot, v);
        searches++;
        Trace t = new Trace();
        t.note("Someone asks where " + plate + " is. The server's HashMap says Lot " + (lotIdx + 1)
                + " in O(1), then the team's searchByPlate finds the space.");
        t.step("searchByPlate", "String searchPlate =", "searchByPlate: looking for plate " + plate + " in Lot " + (lotIdx + 1) + ".");
        t.step("searchByPlate", "for(int i = 0; i<lotList.size(); i++)", "The loop visits every one of the "
                + lot.getSize() + " spaces. It doesn't stop when it finds the car.");
        t.step("searchByPlate", "if(searchPlate.equals(testPlate))", "Compares each parked car's plate with " + plate + ".");
        t.step("searchByPlate", "found = \"Vehicle found in space \" + i;", "Match at space " + space + ".");
        t.step("searchByPlate", "return found;", "Returns \"" + result + "\" after checking all " + lot.getSize()
                + " spaces: O(n) every time.");
        lastChecked = lot.getSize();
        lastCheckedWhat = "searchByPlate loop";
        return "{\"status\":\"found\",\"plate\":" + Json.str(plate) + ",\"lot\":" + lotIdx + ",\"space\":" + space
                + ",\"trace\":" + t.json() + ",\"summary\":" + summaryJson() + "}";
    }

    // empties the sim; 'prefillPct' parks that % of each lot right away (no trace) to test full lots
    public synchronized void reset(int prefillPct) {
        for (String p : ourPlates) Vehicle.releasePlate(p);
        ourPlates.clear();
        driving.clear();
        parkedCars.clear();
        lotOf.clear();
        redirects.clear();
        arrived = parkedEvents = redirected = turnedAway = left = searches = overflow = 0;
        lastChecked = 0;
        lastCheckedWhat = "";
        lots = new ArrayList<>();
        incomingView = new ArrayList<>();
        outgoingView = new ArrayList<>();
        for (int size : ParkingSystem.LOT_SIZES) {
            lots.add(new Lot(size));
            incomingView.add(new LinkedList<>());
            outgoingView.add(new LinkedList<>());
        }
        int pct = Math.max(0, Math.min(100, prefillPct));
        for (int i = 0; i < lots.size() && pct > 0; i++) {
            Lot lot = lots.get(i);
            int want = Math.round(lot.getSize() * pct / 100f);
            for (int tries = 0; lot.countParked() < want && tries < want * 4; tries++) {
                Vehicle v = makeVehicle(randomType(), Vehicle.randomDesignation(), Vehicle.randomEv(), Vehicle.randomHandicapped());
                String plate = v.getLicencePlate();
                boolean ok = false;
                if (!lot.isFull(v)) {
                    int before = lot.countParked();
                    lot.addIncoming(v);
                    try { lot.removeIncoming(); } catch (Exception e) { /* queue had the car */ }
                    ok = lot.countParked() > before;
                }
                if (!ok) ok = lot.parkInSection(v, "general") >= 0;
                if (ok) {
                    ourPlates.add(plate);
                    parkedCars.put(plate, v);
                    lotOf.put(plate, i);
                } else {
                    Vehicle.releasePlate(plate);
                }
            }
        }
    }

    private String error(String message) {
        return "{\"status\":\"error\",\"message\":" + Json.str(message) + "}";
    }

    // ---------- state for the page ----------

    // small per-lot numbers sent back with every action
    private String summaryJson() {
        StringBuilder sb = new StringBuilder("{\"lots\":[");
        for (int i = 0; i < lots.size(); i++) {
            Lot lot = lots.get(i);
            if (i > 0) sb.append(',');
            sb.append("{\"parked\":").append(lot.countParked()).append(",\"sections\":{");
            for (int s = 0; s < ParkingSystem.SECTIONS.length; s++) {
                String sec = ParkingSystem.SECTIONS[s];
                if (s > 0) sb.append(',');
                sb.append(Json.str(sec)).append(":{\"open\":").append(lot.openSpaces(sec))
                  .append(",\"total\":").append(lot.totalSpaces(sec)).append('}');
            }
            sb.append("},\"incoming\":").append(platesJson(incomingView.get(i)))
              .append(",\"outgoing\":").append(platesJson(outgoingView.get(i))).append('}');
        }
        int parkedNow = 0;
        for (Lot lot : lots) parkedNow += lot.countParked();
        sb.append("],\"stats\":{\"arrived\":").append(arrived)
          .append(",\"parkedNow\":").append(parkedNow)
          .append(",\"parked\":").append(parkedEvents)
          .append(",\"overflow\":").append(overflow)
          .append(",\"redirected\":").append(redirected)
          .append(",\"turnedAway\":").append(turnedAway)
          .append(",\"left\":").append(left)
          .append(",\"searches\":").append(searches)
          .append(",\"lastChecked\":").append(lastChecked)
          .append(",\"lastCheckedWhat\":").append(Json.str(lastCheckedWhat))
          .append("}}");
        return sb.toString();
    }

    private static String platesJson(List<Vehicle> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(Json.str(list.get(i).getLicencePlate()));
        }
        return sb.append(']').toString();
    }

    // everything, including each lot's layout and parked cars (used when the tab opens or resets)
    public synchronized String stateJson() {
        StringBuilder sb = new StringBuilder("{\"lots\":[");
        for (int i = 0; i < lots.size(); i++) {
            Lot lot = lots.get(i);
            if (i > 0) sb.append(',');
            List<Space> spaces = lot.getSpaces();
            StringBuilder layout = new StringBuilder();
            for (Space sp : spaces) {
                String sec = Lot.sectionOf(sp);
                layout.append(sec.equals("service") ? 'r' : sec.charAt(0));
            }
            sb.append("{\"size\":").append(lot.getSize()).append(",\"layout\":").append(Json.str(layout.toString())).append(",\"cars\":[");
            boolean first = true;
            for (int s = 0; s < spaces.size(); s++) {
                Vehicle v = spaces.get(s).getFilledBy();
                if (v == null) continue;
                if (!first) sb.append(',');
                first = false;
                String vj = vehicleJson(v);
                sb.append(vj, 0, vj.length() - 1).append(",\"space\":").append(s).append('}');
            }
            sb.append("]}");
        }
        sb.append("],\"summary\":").append(summaryJson()).append('}');
        return sb.toString();
    }
}
