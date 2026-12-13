# DSA1-Final-Project
Group 3's final Project for Stockton DSA1


First Class is a Java Compact file that will create all of the necessary data points for each thing. Those data outputs will then be put into CSV files and exported

## Project Structure

```
DSA1-Final-Project/
├── README.md
├── vehicles.csv
├── lots.csv
└── src/
    └── Parking/
        ├── data/
        │   ├── ParkingDataCreator.java
        │   ├── DatasetReader.java
        │   ├── vehicles.csv
        │   └── lots.csv
        ├── Lots/
        │   ├── Lot.java
        │   ├── Space.java
        │   ├── FacultySpace.java
        │   ├── StudentSpace.java
        │   ├── VisitorSpace.java
        │   ├── ServiceSpace.java
        │   └── HandicapSpace.java
        ├── waiting/
        │   ├── WaitingCar.java
        │   └── WaitingList.java
        └── Vehicles/
            ├── Vehicle.java
            ├── Car.java
            ├── Motorcycle.java
            └── Truck.java
```

| Package | Purpose |
|---------|---------|
| `Parking.data` | Generates the simulated dataset and exports it to CSV files, and reads CSV files back in for the website. |
| `Parking.Lots` | Where vehicles park: parking lots and the different types of spaces. |
| `Parking.waiting` | The priority waiting list for when campus is full. |
| `Parking.Vehicles` | The vehicles being parked: the `Vehicle` base class and its subclasses. |

## Dataset

The project uses a simulated dataset (Option B). Running `ParkingDataCreator` generates:

| Item | Amount |
|------|--------|
| Vehicles | 300 |
| Parking lots | 10 |
| Parking spaces | 500 |
| Designations (priorities) | Student, Faculty, Visitor, Service, plus Handicap spaces |

### vehicles.csv

One row per vehicle.

| Column | Description | Example |
|--------|-------------|---------|
| `vehicleId` | Number from 1 to 300 | `1` |
| `licencePlate` | Unique 6-character plate | `F5LOMF` |
| `type` | `Car`, `Motorcycle` or `Truck` | `Car` |
| `size` | `S`, `M` or `L` | `M` |
| `designation` | `student`, `faculty`, `visitor` or `service` | `student` |
| `ev` | `true` if electric | `false` |
| `handicapped` | `true` if the vehicle needs a handicap space | `false` |

```
vehicleId,licencePlate,type,size,designation,ev,handicapped
1,F5LOMF,Motorcycle,S,faculty,true,false
2,NHV44F,Car,M,student,false,true
3,DL8CA8,Truck,L,student,false,false
```

### lots.csv

One row per parking space.

| Column | Description | Example |
|--------|-------------|---------|
| `lotId` | Lot name, `Lot1` to `Lot10` | `Lot1` |
| `lotSize` | Total number of spaces in that lot | `80` |
| `spaceId` | Lot number plus space number | `L1-009` |
| `spaceType` | `GeneralSpace`, `FacultySpace`, `StudentSpace`, `VisitorSpace`, `ServiceSpace` or `HandicapSpace` | `FacultySpace` |

```
lotId,lotSize,spaceId,spaceType
Lot1,80,L1-001,GeneralSpace
Lot1,80,L1-009,FacultySpace
Lot1,80,L1-033,StudentSpace
```

### Current Dataset Totals

| Vehicle Type | Count | | Designation | Count | | Space Type | Count |
|--------------|-------|-|-------------|-------|-|------------|-------|
| Car | 228 | | Student | 179 | | Student | 222 |
| Truck | 41 | | Faculty | 77 | | Faculty | 122 |
| Motorcycle | 31 | | Visitor | 28 | | General | 63 |
| | | | Service | 16 | | Visitor | 49 |
| | | | | | | Service | 22 |
| | | | | | | Handicap | 22 |

30 vehicles are EV and 17 are handicapped. These numbers change every time the program runs, since the data is random.

## Vehicles

### Vehicle

The parent class that every vehicle type extends. All of a vehicle's data except its size is generated automatically when the vehicle is created.

```java
public Vehicle(String size)
```

| Field | Type | Description |
|-------|------|-------------|
| `size` | `String` | Vehicle size: `"S"`, `"M"` or `"L"`. Set by the subclass. |
| `licencePlate` | `String` | A unique 6-character plate. |
| `ev` | `boolean` | `true` if the vehicle is electric. |
| `designation` | `String` | `"student"`, `"faculty"`, `"visitor"` or `"service"`. |
| `isHandicapped` | `boolean` | `true` if the vehicle needs a handicapped space. |
| `licencePlateStorage` | `static ArrayList<String>` | Every plate used so far, shared by all vehicles. |
| `DESIGNATIONS` | `static final String[]` | The list of valid designations. |
| `DESIGNATION_WEIGHTS` | `static final int[]` | The percentage chance of each designation. |
| `CHARS` | `static final String` | The characters a plate can contain (A-Z, 0-9). |
| `RANDOM` | `static final Random` | The random number generator used for all random values. |

| Method | Description |
|--------|-------------|
| `randomPlate()` | Builds a random 6-character string from `CHARS`, for example `K7Q2ZP`. |
| `generatePlate()` | Calls `randomPlate()` in a `do-while` loop until it gets an unused plate, then stores that plate and returns it. |
| `randomEv()` | Returns `true` 10% of the time. |
| `randomHandicapped()` | Returns `true` 5% of the time. |
| `randomDesignation()` | Picks a designation using `DESIGNATION_WEIGHTS`. |
| `getLicencePlate()` | Returns the licence plate. |
| `getSize()` | Returns the size. |
| `isEv()` | Returns whether the vehicle is electric. |
| `getDesignation()` | Returns the designation. |
| `isHandicapped()` | Returns whether the vehicle needs a handicapped space. |

### Subclasses

| Class | Size |
|-------|------|
| `Car` | `"M"` (medium) |
| `Motorcycle` | `"S"` (small) |
| `Truck` | `"L"` (large) |

Each subclass passes its size to `Vehicle` through `super(...)`, so creating a vehicle is just:

```java
Vehicle v = new Car();
```

Subclasses inherit all of the getters from `Vehicle`.

## How Random Values Are Generated

### Licence Plates

1. `randomPlate()` picks 6 random characters from A-Z and 0-9.
2. `generatePlate()` checks whether that plate is already in `licencePlateStorage`.
3. If the plate is taken, the loop generates a new one. If it's free, the plate is added to the storage list and returned.

`licencePlateStorage` is `static`, so every vehicle checks against the same list and no two vehicles can share a plate. With 36 possible characters in 6 positions, there are over 2 billion possible plates, so a repeat is rare.

### EV and Handicapped

`RANDOM.nextInt(100)` gives a number from 0 to 99. The vehicle is EV if the number is below 10, giving a 10% chance, and handicapped if it's below 5, giving a 5% chance.

### Designation

| Designation | Chance |
|-------------|--------|
| Student | 60% |
| Faculty | 25% |
| Visitor | 10% |
| Service | 5% |

`randomDesignation()` rolls a number from 0 to 99 and adds up the weights in order. The first designation whose running total is higher than the roll is chosen. To change the mix, edit `DESIGNATION_WEIGHTS` and keep the total at 100.

### Vehicle Type

`ParkingDataCreator` picks each vehicle's type:

| Type | Chance |
|------|--------|
| Car | 75% |
| Truck | 15% |
| Motorcycle | 10% |

## Lots

### Space

The base class for a single parking space. A plain `Space` accepts any vehicle and is labeled `GeneralSpace` in the CSV.

| Field | Type | Description |
|-------|------|-------------|
| `isFull` | `Boolean` | `true` if a vehicle is parked here. Starts as `false`. |
| `filledBy` | `Vehicle` | The vehicle parked here, or `null` if empty. |

| Constructor / Method | Description |
|--------|-------------|
| `Space()` | Creates an empty space. |
| `Space(Vehicle vehicle)` | Creates a space that's already filled by the given vehicle. |
| `parkVehicle(Vehicle vehicle)` | Parks the vehicle and returns `true` if the space is empty, otherwise returns `false`. |
| `getFilledBy()` | Returns the vehicle parked here, or `null`. |

### Space Subclasses

Each subclass overrides `parkVehicle()` so that only the right kind of vehicle can park there. If the vehicle doesn't qualify, or the space is already full, `parkVehicle()` returns `false`.

| Class | Who can park |
|-------|--------------|
| `FacultySpace` | Vehicles with designation `"faculty"` |
| `StudentSpace` | Vehicles with designation `"student"` |
| `VisitorSpace` | Vehicles with designation `"visitor"` |
| `ServiceSpace` | Vehicles with designation `"service"` |
| `HandicapSpace` | Vehicles where `isHandicapped()` is `true` |

### Lot

A parking lot made up of a list of spaces.

```java
public Lot(int sizeInit)
```

The constructor takes the total number of spaces and splits them by type:

| Space Type | Share of Lot |
|------------|--------------|
| Student | 45% |
| Faculty | 25% |
| Visitor | 10% |
| Service | 5% |
| Handicap | 5% |
| General (`Space`) | Remainder (about 10%) |

Each count is rounded down with `Math.floor`. Any spaces left over, from the remaining percentage plus rounding, become general `Space` objects that accept any vehicle.

| Method | Description |
|--------|-------------|
| `getSize()` | Returns the total number of spaces in the lot. |
| `getSpaces()` | Returns every space in the lot. |
| `getFacultySpaces()` | Returns a list of all `FacultySpace`s in the lot. |
| `getStudentSpaces()` | Returns a list of all `StudentSpace`s in the lot. |
| `getVisitorSpaces()` | Returns a list of all `VisitorSpace`s in the lot. |
| `getServiceSpaces()` | Returns a list of all `ServiceSpace`s in the lot. |
| `getHandicapSpaces()` | Returns a list of all `HandicapSpace`s in the lot. |

## Data

### ParkingDataCreator

The program's entry point. It creates all of the vehicles and lots, then writes them to the CSV files.

| Constant / Method | Description |
|--------|-------------|
| `NUM_VEHICLES` | Number of vehicles to create (300). |
| `LOT_SIZES` | Size of each of the 10 lots: 80, 70, 60, 50, 50, 45, 45, 40, 30, 30 (500 total). |
| `randomVehicle()` | Returns a random `Car`, `Truck` or `Motorcycle`. |
| `writeVehiclesCsv()` | Writes every vehicle to `vehicles.csv`. |
| `writeLotsCsv()` | Writes every space in every lot to `lots.csv`. |

## Running

1. Open the project in IntelliJ.
2. Open `ParkingDataCreator` and click the green run arrow next to `main`.
3. The console prints `Created 300 vehicles and 10 lots.`
4. `vehicles.csv` and `lots.csv` appear in the project root folder. If they don't show up, right-click the project and choose **Reload from Disk**.

Each run generates new random data and overwrites the old CSV files.

## Website (parking map GUI)

A browser GUI for the parking system. The Java code runs as a small local web server, and the page in `web/` draws the campus map and sends every action to it.

1. In IntelliJ, open `src/Parking/server/ParkingServer.java` and click the green run arrow next to `main`.
2. The console prints `Parking website running. Open http://localhost:8080 in your browser.`
3. Open http://localhost:8080. Stop the server with the red square in IntelliJ before running it again.

| File | Purpose |
|------|---------|
| `Parking.server.ParkingServer` | Starts the web server (Java's built-in `HttpServer`, no libraries) and serves `web/` |
| `Parking.server.ParkingSystem` | The 8 lots (100, 80, 70, 60, 60, 50, 40, 40 spaces) and the park, leave, search and Dev rules |
| `Parking.server.Simulation` | The Simulation tab's own 8 lots, and the trace of which `Lot.java` and `WaitingList.java` lines ran for each car |
| `web/index.html`, `styles.css`, `app.js` | The map, hover popups, park form, Dev tab and light/dark mode |
| `web/sim.js` | The Simulation tab: moving cars and the code walk-through |

Parking rules on the website:
- A car parks in its designation's section of the lot it was clicked on, then overflows into that lot's general spaces.
- If the lot is full for that car, the page suggests other lots with room.
- A handicapped car uses handicap spaces. If they're full, the user chooses another space in the same lot or a different lot with open handicap spaces.
- Plates are 6 characters (A-Z, 0-9) and unique. A blank plate gets a random one.
- The Dev tab adds random cars with the project's random rules, each placed in a random lot with room.

### Waiting list

When no open space on campus fits a car, the page offers **Join waiting list**. Dev tab cars join automatically.

| Class | Purpose |
|------|---------|
| `Parking.waiting.WaitingCar` | One waiting car. `compareTo` orders cars by priority, then by who joined first |
| `Parking.waiting.WaitingList` | Java's `PriorityQueue` (a heap) of waiting cars |

- **Priority:** handicapped, faculty, service, student, visitor.
- Every time a car leaves, its space goes to the highest-priority waiting car **that can use it**. Cars that don't fit that space keep their place in line.
- **Why a priority queue:** a plain queue only knows arrival order, and a sorted list is O(n) to add to.
- **Big-O:** joining is O(log n). Serving is O(log n) when the first car fits, or O(n log n) if every car has to be checked. Finding or removing a plate is O(n).
- **Undo** covers joining, leaving the list, and cars that were parked from it.
- The Simulation tab has its own waiting list that works the same way.

### Loading a dataset

The **Dataset** card on the Dev tab fills the campus from CSV files, read by `Parking.data.DatasetReader`.

- **Load project dataset** uses `vehicles.csv` and `lots.csv` from `src/Parking/data`. `ParkingDataCreator` writes new files to the project root instead, so load those with **Your own files**, or copy them into that folder.
- **Your own files** takes a vehicles file, a lots file, or both, in the same format.
- Cars arrive in file order, and any that don't fit join the waiting list.
- Loading replaces every car on campus and can't be undone. If a file has a mistake, the page says which line and nothing changes.
- Limits: 10 lots, 300 spaces per lot, and 5,000 vehicles.
- **Use standard lots** goes back to the website's own 8 lots.

Other website features:
- **Undo** (top bar) reverses the last park, leave, Dev batch or Dev departure. It's a stack, so it undoes the newest action first. Reset can't be undone.
- **Park me anywhere** sends the car to the lot with the most room for it.
- The lot popup draws every space, colored by section and filled when taken.
- The park form remembers your last vehicle type, designation and checkboxes.
- Leaving a car asks for confirmation first.
- The page checks the server every 3 seconds, so several open tabs stay in sync.
- The **Dev** tab has campus stats (parked and turned away per group), an occupancy-over-time chart, preset buttons, number boxes next to the sliders, and random departures that go through each lot's outgoing queue.

### Simulation tab

An animated campus day that walks through the real code. It uses its own 8 lots, so it never changes the cars on the Map tab.
- Cars drive in on the roads, wait in a lot's **incoming queue** at the gate, park in a stall, stay a while, wait in the **outgoing queue**, then drive off.
- Every car goes through the `Lot` methods: `isFull` → `addIncoming` → `removeIncoming` → `parkVehicle`, then `parkInSection` for general overflow. Cars leave through `addOutgoing` → `removeOutgoing`, and now and then a random car is looked up with `searchByPlate`.
- If a lot has no room, the car is sent to the lot with the most room for it, or to the waiting area when campus is full.
- When a car leaves, its space goes to the first waiting car that can use it. The page shows the line and the average wait.
- Cars are only turned away after being sent to too many lots, or when 300 cars are already waiting.
- To see the waiting list quickly, use **Algorithm focus** with "Lots start full" at 100%.
- The **code walk-through** shows the `Lot.java` method that's running, highlights the current line, and explains it in plain English (e.g. `filledStudent (12) >= nStudentSpaces (27)? false`). The server reads `Lot.java` itself to find the line numbers, so they stay right when the file changes. Click a car to follow it.
- **Styles:** Normal day, Morning rush / evening exit, Special event (a wave of visitors), and Algorithm focus (one car at a time; the map waits for each line of code).
- **Controls:** Play/Pause (space bar), Step (→ key, one line of code at a time), speed, arrivals per hour, average stay, and "lots start full" to try full lots straight away.
- A table shows each lot's incoming and outgoing queues and its counters (`filledStudent` / `nStudentSpaces`, and so on), and the live stats say how many spaces the last step checked.
- To run a second copy of the server, start it with `-Dport=8081` (the default is 8080).
