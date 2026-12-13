// Simulation tab. The Java server (Simulation.java) runs every car through the team's Lot methods
// and sends back a "trace" of the Lot.java and WaitingList.java lines that ran. This file only animates the cars and
// plays those traces in the code panel. It reuses helpers from app.js ($, el, api, chip, esc,
// drawBase, LOT_LAYOUT, LABELS, LAYOUT_SECTION, SECTIONS).

(() => {
  // ---------- map geometry (viewBox 1000 x 640) ----------

  const CROSS = [500, 325];
  const ENTRANCES = [[0, 325], [1000, 325], [500, 0], [500, 640]];
  // for each lot: the point on a road's center line, any driveway corners, and the lot's gate
  const GATES = [
    { road: [285, 325], drive: [[285, 125]], gate: [270, 125] },
    { road: [500, 107], drive: [], gate: [545, 107] },
    { road: [762, 325], drive: [[762, 103]], gate: [775, 103] },
    { road: [130, 325], drive: [], gate: [130, 375] },
    { road: [340, 325], drive: [], gate: [340, 375] },
    { road: [500, 562], drive: [], gate: [430, 562] },
    { road: [500, 421], drive: [], gate: [545, 421] },
    { road: [500, 538], drive: [], gate: [545, 538] },
    { road: [845, 325], drive: [], gate: [845, 375] }   // the waiting area (not a lot)
  ];
  const WAIT = 8;                                       // its index in GATES
  const WAIT_AREA = { x: 725, y: 375, w: 240, h: 84 };
  const WAIT_COLS = 13, WAIT_ROWS = 4;                  // more cars than this become a "+N"
  // the waiting area takes the top of Residence Halls
  const SIM_BUILDINGS = BUILDINGS.map((b) => (b.name === "Residence Halls" ? { ...b, y: 471, h: 114 } : b));
  const DRIVEWAYS = [
    { x: 278, y: 118, w: 14, h: 190 }, { x: 520, y: 100, w: 25, h: 14 }, { x: 755, y: 96, w: 14, h: 210 },
    { x: 123, y: 345, w: 14, h: 30 }, { x: 333, y: 345, w: 14, h: 30 }, { x: 430, y: 555, w: 50, h: 14 },
    { x: 520, y: 414, w: 25, h: 14 }, { x: 520, y: 531, w: 25, h: 14 },
    { x: 838, y: 345, w: 14, h: 30 }
  ];
  const LANE = 12;          // cars drive on the right-hand side of the road
  const QUEUE_GAP = 16;     // space between queued cars
  const QUEUE_SHOWN = 8;    // more than this become a "+N" badge

  const SPEEDS = [0.1, 0.25, 0.5, 0.75, 1, 1.5, 2, 3, 5];
  const SIM_MIN_PER_SEC = 3;  // at 1x, one real second = 3 simulated minutes (a 12-hour day takes 4 minutes)
  const GATE_IN_MIN = 0.6;    // simulated minutes a lot's gate takes to let one car in
  const GATE_OUT_MIN = 0.4;   // ... and to let one car out
  const MIX = [["student", 60], ["faculty", 25], ["visitor", 10], ["service", 5]];

  const STYLES = {
    normal: { name: "Normal day", desc: "Cars arrive at a steady pace and stay a few hours, so the lots settle into a steady level." },
    rush:   { name: "Morning rush / evening exit", desc: "A wave of arrivals from 7 to 9 AM fills lots: queues build, cars get redirected, and the waiting list grows if campus fills up. Most leave between 4 and 6 PM." },
    event:  { name: "Special event", desc: "From 10 AM to noon, mostly visitors flood in, filling visitor sections and spilling into general spaces." },
    focus:  { name: "Algorithm focus", desc: "One car at a time, slowly. The map waits on every line of code. Pause and use Step to go one line at a time while presenting." }
  };

  // ---------- state ----------

  const S = {
    ready: false, visible: false, running: false, stepRun: false,
    style: "normal", speedIdx: 4,
    simTime: 0, nextArrival: 0, nextSearch: 90,
    gen: 0,                       // bumps on reset, so late server replies are ignored
    lots: [],                     // { size, layout, stalls: [{x,y,w,h}], cells:[] }
    cars: new Map(),              // plate -> car
    summary: null, source: null,
    inTimer: [], outTimer: [], inBusy: [], outBusy: [], enqueuing: [],
    focusStep: 0, focusWait: 0,
    follow: null, autoFollow: null,
    trace: { cur: null, queue: [], timer: 0, method: null },
    waitedMin: 0, waitedCars: 0,  // for the average wait
    log: [], lastRender: 0, lastT: 0
  };
  let chain = Promise.resolve();
  let opsPending = 0;

  const speed = () => SPEEDS[S.speedIdx];
  const isFocus = () => S.style === "focus";
  const rnd = (a, b) => a + Math.random() * (b - a);
  const pick = (arr) => arr[Math.floor(Math.random() * arr.length)];

  // all server calls run one at a time, in order
  function op(path, params = {}) {
    const gen = S.gen;
    opsPending++;
    const p = chain.then(() => api(path, params)).then((r) => {
      if (gen !== S.gen) return null;
      if (r && r.summary) { S.summary = r.summary; }
      return r;
    }).catch(() => {
      if (gen === S.gen) { $("simSummary").textContent = "Can't reach the Java server. Start ParkingServer, then reload."; S.running = false; renderPlay(); }
      return null;
    }).finally(() => { opsPending--; });
    chain = p;
    return p;
  }

  // ---------- paths ----------

  const onH = (p) => p[1] === 325, onV = (p) => p[0] === 500;
  function roadRoute(a, b) {
    return (onH(a) && onH(b)) || (onV(a) && onV(b)) ? [a, b] : [a, CROSS, b];
  }
  const pathIn = (lot) => [GATES[lot].road, ...GATES[lot].drive, GATES[lot].gate];
  const pathOut = (lot) => pathIn(lot).slice().reverse();
  const routeIn = (ent, lot) => [...roadRoute(ent, GATES[lot].road), ...pathIn(lot).slice(1)];
  const routeLotToLot = (a, b) => [...pathOut(a), ...roadRoute(GATES[a].road, GATES[b].road).slice(1), ...pathIn(b).slice(1)];
  const routeOut = (a, ent) => [...pathOut(a), ...roadRoute(GATES[a].road, ent).slice(1)];

  // turns corner points into a drivable path, shifting road segments into the right-hand lane
  function makePath(points) {
    const pts = [];
    for (let i = 0; i < points.length - 1; i++) {
      const a = points[i], b = points[i + 1];
      const dx = b[0] - a[0], dy = b[1] - a[1], L = Math.hypot(dx, dy);
      if (L < 0.5) continue;
      const laned = (a[1] === 325 && b[1] === 325) || (a[0] === 500 && b[0] === 500);
      const ox = laned ? (-dy / L) * LANE : 0, oy = laned ? (dx / L) * LANE : 0;
      pts.push([a[0] + ox, a[1] + oy], [b[0] + ox, b[1] + oy]);
    }
    if (!pts.length) pts.push(points[0], points[0]);
    const cum = [0];
    for (let i = 1; i < pts.length; i++) cum.push(cum[i - 1] + Math.hypot(pts[i][0] - pts[i - 1][0], pts[i][1] - pts[i - 1][1]));
    return { pts, cum, len: cum[cum.length - 1] };
  }
  function posAt(path, s) {
    const { pts, cum } = path;
    s = Math.max(0, Math.min(s, path.len));
    let i = 1;
    while (i < cum.length - 1 && cum[i] < s) i++;
    const a = pts[i - 1], b = pts[i];
    const seg = cum[i] - cum[i - 1] || 1, t = (s - cum[i - 1]) / seg;
    return { x: a[0] + (b[0] - a[0]) * t, y: a[1] + (b[1] - a[1]) * t, ang: Math.atan2(b[1] - a[1], b[0] - a[0]) };
  }

  // a point 'd' back from a lot's gate along its approach (where queued cars wait)
  function queuePoint(lot, d) {
    const pts = pathOut(lot);
    let left = d;
    for (let i = 0; i < pts.length - 1; i++) {
      const a = pts[i], b = pts[i + 1], L = Math.hypot(b[0] - a[0], b[1] - a[1]);
      if (left <= L || i === pts.length - 2) {
        const t = left / L;
        return { x: a[0] + (b[0] - a[0]) * t, y: a[1] + (b[1] - a[1]) * t, ang: Math.atan2(a[1] - b[1], a[0] - b[0]) };
      }
      left -= L;
    }
    return { x: pts[0][0], y: pts[0][1], ang: 0 };
  }

  function inward(lot) {
    const p = LOT_LAYOUT[lot], g = GATES[lot].gate;
    if (g[0] === p.x) return [1, 0];
    if (g[0] === p.x + p.w) return [-1, 0];
    if (g[1] === p.y) return [0, 1];
    return [0, -1];
  }
  // where cars wait inside the lot for the outgoing queue
  function exitPoint(lot, idx) {
    const g = GATES[lot].gate, [ix, iy] = inward(lot);
    const px = iy, py = -ix;
    const d = 12 + idx * 13;
    return { x: g[0] + ix * 9 + px * d, y: g[1] + iy * 9 + py * d, ang: Math.atan2(-py, -px) };
  }

  // where the car at position 'idx' of the waiting list waits: left to right, top row first
  function waitPoint(idx) {
    const c = idx % WAIT_COLS, r = Math.floor(idx / WAIT_COLS);
    return { x: WAIT_AREA.x + 18 + c * 17, y: WAIT_AREA.y + 32 + r * 13, ang: 0 };
  }

  // stall rectangles inside each lot, in the same order as the lot's spaces
  function buildStalls(lot, size) {
    const p = LOT_LAYOUT[lot];
    const X = p.x + 7, Y = p.y + 24, W = p.w - 14, H = p.h - 31;
    const cols = Math.ceil(Math.sqrt((size * W) / H)), rows = Math.ceil(size / cols);
    const cw = W / cols, ch = H / rows;
    const out = [];
    for (let i = 0; i < size; i++) {
      const r = Math.floor(i / cols), c = i % cols;
      out.push({ x: X + c * cw, y: Y + r * ch, w: cw, h: ch });
    }
    return out;
  }

  // ---------- drawing ----------

  function drawMap() {
    const svg = $("simMap");
    svg.innerHTML = "";
    drawBase(svg, SIM_BUILDINGS);
    DRIVEWAYS.forEach((d) => el("rect", { x: d.x, y: d.y, width: d.w, height: d.h, class: "road" }, svg));
    el("rect", { x: WAIT_AREA.x, y: WAIT_AREA.y, width: WAIT_AREA.w, height: WAIT_AREA.h, rx: 10, class: "sim-wait-area" }, svg);
    el("text", { x: WAIT_AREA.x + 9, y: WAIT_AREA.y + 17, class: "sim-lot-name" }, svg).textContent = "Waiting area";
    S.waitText = el("text", { x: WAIT_AREA.x + WAIT_AREA.w - 9, y: WAIT_AREA.y + 17, class: "sim-lot-count" }, svg);
    S.lotLayer = el("g", {}, svg);
    S.carLayer = el("g", {}, svg);
    S.badgeLayer = el("g", { "pointer-events": "none" }, svg);
    S.lots.forEach((lot, i) => {
      const p = LOT_LAYOUT[i];
      const g = el("g", { class: "lot sim-lot ok", "data-lot": i }, S.lotLayer);
      lot.g = g;
      el("rect", { x: p.x, y: p.y, width: p.w, height: p.h, rx: 10, class: "lot-bg" }, g);
      const name = el("text", { x: p.x + 9, y: p.y + 16, class: "sim-lot-name" }, g);
      name.textContent = "Lot " + (i + 1);
      lot.countText = el("text", { x: p.x + p.w - 9, y: p.y + 16, class: "sim-lot-count" }, g);
      lot.cells = lot.stalls.map((st, s) => el("rect", {
        x: st.x + 1, y: st.y + 1, width: Math.max(1, st.w - 2), height: Math.max(1, st.h - 2), rx: 1.5,
        class: "sim-stall", "data-sec": lot.layout[s]
      }, g));
      const gt = GATES[i].gate, [ix, iy] = inward(i);
      el("rect", { x: gt[0] - (iy ? 9 : 2), y: gt[1] - (ix ? 9 : 2), width: iy ? 18 : 4, height: ix ? 18 : 4, class: "sim-gate" }, g);
      lot.badge = el("g", { class: "sim-badge", visibility: "hidden" }, S.badgeLayer);
      const q = queuePoint(i, 10 + QUEUE_SHOWN * QUEUE_GAP);
      el("rect", { x: q.x - 15, y: q.y - 9, width: 30, height: 18, rx: 9 }, lot.badge);
      lot.badgeText = el("text", { x: q.x, y: q.y + 4 }, lot.badge);
      g.addEventListener("mousemove", (e) => showLotTip(e, i));
      g.addEventListener("mouseleave", () => ($("simTip").hidden = true));
    });
    S.carLayer.addEventListener("click", (e) => {
      const g = e.target.closest("[data-plate]");
      if (g) setFollow(g.dataset.plate);
    });
  }

  function carSize(type) {
    return type === "Truck" ? [16, 8] : type === "Motorcycle" ? [9, 4.5] : [13, 7];
  }

  function makeCarEl(car) {
    const g = el("g", { class: `scar d-${car.desig}`, "data-plate": car.plate }, S.carLayer);
    const [L, W] = carSize(car.type);
    el("circle", { r: 11, class: "scar-ring" }, g);
    el("rect", { x: -L / 2, y: -W / 2, width: L, height: W, rx: 2, class: "scar-body" }, g);
    el("rect", { x: L / 2 - 4, y: -W / 2 + 1, width: 2.5, height: W - 2, rx: 1, class: "scar-glass" }, g);
    if (car.hc) el("circle", { r: 1.8, class: "scar-hc" }, g);
    const t = el("title", {}, g);
    t.textContent = `${car.plate}: ${car.type}, ${car.desig}${car.hc ? ", handicapped" : ""}${car.ev ? ", EV" : ""}. Click to follow.`;
    car.el = g;
    placeCar(car);
  }

  function placeCar(car) {
    let ang = car.ang * 180 / Math.PI, sc = 1;
    if (car.state === "parked") {
      const st = S.lots[car.lot].stalls[car.space];
      const [L] = carSize(car.type);
      sc = Math.min(1, (Math.min(st.w, st.h) - 2) / L, (Math.max(st.w, st.h) - 2) / L);
      ang = st.h >= st.w ? 90 : 0;
    }
    car.el.setAttribute("transform", `translate(${car.x.toFixed(1)} ${car.y.toFixed(1)}) rotate(${ang.toFixed(1)})${sc < 1 ? ` scale(${sc.toFixed(2)})` : ""}`);
    car.el.classList.toggle("followed", car.plate === S.follow || car.plate === S.autoFollow);
    car.el.classList.toggle("away", car.flag === "away");
    car.el.classList.toggle("redirect", car.flag === "redirect");
    car.el.classList.toggle("parked", car.state === "parked");
  }

  function removeCar(car) {
    if (car.el) car.el.remove();
    S.cars.delete(car.plate);
    if (S.follow === car.plate) setFollow(null);
    if (S.autoFollow === car.plate) S.autoFollow = null;
  }

  // ---------- server state ----------

  async function loadState(prefill) {
    S.gen++;
    chain = Promise.resolve();
    const gen = S.gen;
    let st;
    try {
      if (!S.source) S.source = await (await fetch("/api/sim/source", { cache: "no-store" })).json();
      st = await api("/api/sim/reset", { prefill });
    } catch (e) {
      $("simSummary").textContent = "Can't reach the Java server. Start ParkingServer, then reload.";
      return;
    }
    if (gen !== S.gen) return;
    S.cars.forEach((c) => c.el && c.el.remove());
    S.cars.clear();
    S.lots = st.lots.map((l, i) => ({ size: l.size, layout: l.layout, stalls: buildStalls(i, l.size) }));
    S.summary = st.summary;
    S.simTime = 0;
    S.nextArrival = 0;
    S.nextSearch = 90;
    S.inTimer = S.lots.map(() => 0); S.outTimer = S.lots.map(() => 0);
    S.inBusy = S.lots.map(() => false); S.outBusy = S.lots.map(() => false);
    S.enqueuing = S.lots.map(() => 0);
    S.focusStep = 0; S.focusWait = 0;
    S.waitedMin = 0; S.waitedCars = 0;
    S.follow = null; S.autoFollow = null;
    S.trace = { cur: null, queue: [], timer: 0, method: null };
    S.log = [];
    drawMap();
    st.lots.forEach((l, i) => l.cars.forEach((c) => {
      const st2 = S.lots[i].stalls[c.space];
      const car = {
        plate: c.plate, type: c.type, desig: c.designation, hc: c.handicapped, ev: c.ev,
        lot: i, space: c.space, state: "parked", x: st2.x + st2.w / 2, y: st2.y + st2.h / 2, ang: 0,
        leaveAt: isFocus() ? Infinity : rnd(10, avgStay() * 1.5)
      };
      S.cars.set(car.plate, car);
      makeCarEl(car);
    }));
    showCode(null);
    $("codeCaption").textContent = "Press Play (or Step) to start. The code of each step appears here.";
    $("codeSteps").innerHTML = "";
    addLog(`Simulation reset: ${STYLES[S.style].name}${prefill ? `, lots start ${prefill}% full` : ""}`);
    S.ready = true;
    renderPanels(true);
  }

  // ---------- the simulated world ----------

  const avgStay = () => +$("simStay").value * 60;
  const baseRate = () => +$("simRate").value;
  const dayMin = () => S.simTime % 720;

  function rate() {
    const m = dayMin(), b = baseRate();
    if (S.style === "rush") return m < 120 ? b * 5 : m < 240 ? b : m < 480 ? b * 0.6 : b * 0.3;
    if (S.style === "event") return m >= 180 && m < 300 ? b * 4.5 : b * 0.5;
    return b;
  }

  function pickDesignation() {
    if (S.style === "event" && dayMin() >= 180 && dayMin() < 300 && Math.random() < 0.8) return "visitor";
    let r = Math.random() * 100;
    for (const [d, w] of MIX) { if ((r -= w) < 0) return d; }
    return "student";
  }

  function stayFor(car) {
    const base = Math.floor(S.simTime / 720) * 720, m = dayMin();
    if (S.style === "rush" && m < 240) return Math.max(S.simTime + 30, base + rnd(540, 660));
    if (S.style === "event" && m >= 180 && m < 300 && car.desig === "visitor") return base + rnd(480, 540);
    return S.simTime + avgStay() * rnd(0.5, 1.5);
  }

  async function spawn(designation) {
    const r = await op("/api/sim/arrive", { designation });
    if (!r || r.status !== "arrived") return;
    const ent = pick(ENTRANCES);
    const c = r.car;
    const car = {
      plate: c.plate, type: c.type, desig: c.designation, hc: c.handicapped, ev: c.ev,
      lot: r.lot, state: "drive", path: makePath(routeIn(ent, r.lot)), s: 0, x: ent[0], y: ent[1], ang: 0
    };
    const p0 = posAt(car.path, 0);
    Object.assign(car, p0);
    S.cars.set(car.plate, car);
    makeCarEl(car);
    receiveTrace(car.plate, r.trace);
  }

  async function enqueue(car) {
    car.state = "enqueuing";
    S.enqueuing[car.lot]++;
    const r = await op("/api/sim/enqueue", { plate: car.plate, lot: car.lot });
    S.enqueuing[car.lot] = Math.max(0, S.enqueuing[car.lot] - 1);
    if (!r || r.status !== "queued") return;
    car.state = "queued";
    receiveTrace(car.plate, r.trace);
  }

  async function processGate(lot) {
    S.inBusy[lot] = true;
    const r = await op("/api/sim/process", { lot });
    S.inBusy[lot] = false;
    S.inTimer[lot] = isFocus() ? 0 : GATE_IN_MIN;
    if (!r || r.status === "empty" || r.status === "error") return;
    const car = S.cars.get(r.plate);
    receiveTrace(r.plate, r.trace);
    if (!car) return;
    const pos = [car.x, car.y];
    if (r.status === "parked") {
      const st = S.lots[lot].stalls[r.space];
      const g = GATES[lot].gate, [ix, iy] = inward(lot);
      car.space = r.space;
      car.state = "toStall";
      car.flag = null;
      car.path = makePath([pos, g, [g[0] + ix * 10, g[1] + iy * 10], [st.x + st.w / 2, st.y + st.h / 2]]);
      car.s = 0;
      addLog(`${r.plate} parked in Lot ${lot + 1}, ${r.section} space ${r.space}${r.overflow ? " (overflow)" : ""}`);
    } else if (r.status === "redirect") {
      car.lot = r.toLot;
      car.flag = "redirect";
      car.state = "drive";
      car.path = makePath([pos, ...routeLotToLot(lot, r.toLot)]);
      car.s = 0;
      addLog(`${r.plate}: Lot ${lot + 1} full, sent to Lot ${r.toLot + 1}`);
    } else if (r.status === "waiting") {
      car.flag = null;
      car.state = "toWait";
      car.waitSince = S.simTime;
      car.path = makePath([pos, ...routeLotToLot(lot, WAIT)]);
      car.s = 0;
      addLog(`${r.plate} joined the waiting list (number ${r.position})`);
    } else if (r.status === "turnedAway") {
      car.flag = "away";
      car.state = "leaving";
      car.path = makePath([pos, ...routeOut(lot, pick(ENTRANCES))]);
      car.s = 0;
      addLog(`${r.plate} turned away`);
    }
  }

  // a waiting car got a space: drive there from the waiting area
  function driveToSpace(car) {
    const st = S.lots[car.lot].stalls[car.space], g = GATES[car.lot].gate, [ix, iy] = inward(car.lot);
    car.el.style.display = "";
    car.state = "toStall";
    car.path = makePath([[car.x, car.y], ...routeLotToLot(WAIT, car.lot),
      [g[0] + ix * 10, g[1] + iy * 10], [st.x + st.w / 2, st.y + st.h / 2]]);
    car.s = 0;
  }

  function serveCars(served) {
    for (const s of served) {
      addLog(`${s.plate} got a space from the waiting list: Lot ${s.lot + 1}, ${s.section} space ${s.space}`);
      const car = S.cars.get(s.plate);
      if (!car) continue;
      S.waitedMin += S.simTime - car.waitSince;
      S.waitedCars++;
      car.lot = s.lot;
      car.space = s.space;
      // still on its way to the waiting area: let it get there first, so it stays on the road
      if (car.state === "toWait") car.called = true;
      else driveToSpace(car);
    }
  }

  async function requestExit(car) {
    car.state = "exitReq";
    const r = await op("/api/sim/exit", { plate: car.plate });
    if (!r || r.status !== "exitQueued") { car.state = "parked"; car.leaveAt = Infinity; return; }
    car.state = "exitQ";
    receiveTrace(car.plate, r.trace);
  }

  async function processExitGate(lot) {
    S.outBusy[lot] = true;
    const r = await op("/api/sim/processExit", { lot });
    S.outBusy[lot] = false;
    S.outTimer[lot] = isFocus() ? 0 : GATE_OUT_MIN;
    if (!r || r.status !== "left") return;
    const car = S.cars.get(r.plate);
    const shown = receiveTrace(r.plate, r.trace);
    addLog(`${r.plate} left Lot ${lot + 1} (space ${r.space} is free)`);
    serveCars(r.served);
    showServeTrace(r, shown);
    if (!car) return;
    car.state = "leaving";
    car.path = makePath([[car.x, car.y], ...routeOut(lot, pick(ENTRANCES))]);
    car.s = 0;
  }

  async function searchRandom() {
    const r = await op("/api/sim/search");
    if (!r || r.status !== "found") {
      if (r && r.message) addLog(r.message);
      return;
    }
    receiveTrace(r.plate, r.trace);
    addLog(`Searched for ${r.plate}: Lot ${r.lot + 1}, space ${r.space}`);
    const cell = S.lots[r.lot] && S.lots[r.lot].cells[r.space];
    if (cell) {
      cell.classList.remove("found");
      void cell.getBBox();
      cell.classList.add("found");
      setTimeout(() => cell.classList.remove("found"), 3000);
    }
  }

  function moveAlong(car, dist) {
    car.s += dist;
    Object.assign(car, posAt(car.path, car.s));
    return car.s >= car.path.len;
  }
  function glideTo(car, t, dist) {
    const dx = t.x - car.x, dy = t.y - car.y, d = Math.hypot(dx, dy);
    if (d <= dist || d < 0.5) { car.x = t.x; car.y = t.y; car.ang = t.ang; return true; }
    car.x += (dx / d) * dist; car.y += (dy / d) * dist; car.ang = Math.atan2(dy, dx);
    return false;
  }

  function busyCars() {
    for (const c of S.cars.values()) if (c.state === "waiting" ? !c.settled : c.state !== "parked") return true;
    return false;
  }

  function focusTick(dt) {
    if (busyCars() || opsPending || traceBusy()) { S.focusWait = 0.4; return; }
    S.focusWait -= dt;
    if (S.focusWait > 0) return;
    S.focusWait = 0.4;
    const parked = [...S.cars.values()].filter((c) => c.state === "parked");
    const plan = ["arrive", "arrive", "arrive", "leave", "arrive", "search"];
    // once two cars are waiting, let one leave so the waiting list gets to run
    const what = S.summary && S.summary.waiting.count >= 2 ? "leave" : plan[S.focusStep++ % plan.length];
    if (what === "leave" && parked.length) { pick(parked).leaveAt = S.simTime; return; }
    if (what === "search" && parked.length) { searchRandom(); return; }
    spawn(pickDesignation());
  }

  function advanceWorld(dt) {
    const s = speed();
    const dtMin = dt * SIM_MIN_PER_SEC * s;
    S.simTime += dtMin;
    // while Step is waiting for the next line of code, cars hurry so there's no long wait
    const move = 150 * Math.sqrt(s) * dt * (s >= 1 ? 1 : Math.sqrt(s)) * (S.stepRun ? 4 : 1);

    if (isFocus()) {
      focusTick(dt);
    } else {
      let spawned = 0;
      const onRoad = [...S.cars.values()].filter((c) => c.state !== "parked" && c.state !== "waiting").length;
      while (S.simTime >= S.nextArrival && spawned < 3) {
        const r = Math.max(1, rate());
        S.nextArrival += (-Math.log(1 - Math.random()) * 60) / r;
        if (onRoad + spawned < 150 && opsPending < 25) { spawn(pickDesignation()); spawned++; }
      }
      if (S.simTime >= S.nextSearch) {
        S.nextSearch = S.simTime + 90;
        if ([...S.cars.values()].some((c) => c.state === "parked")) searchRandom();
      }
    }

    const sum = S.summary;
    const line = new Map(sum ? sum.waiting.plates.map((p, i) => [p, i]) : []); // plate -> place in line
    let exits = 0;
    for (const car of [...S.cars.values()]) {
      switch (car.state) {
        case "drive": {
          const qlen = (sum ? sum.lots[car.lot].incoming.length : 0) + S.enqueuing[car.lot];
          const stopAt = car.path.len - (8 + Math.min(qlen, QUEUE_SHOWN) * QUEUE_GAP);
          if (moveAlong(car, Math.min(move, Math.max(0, stopAt - car.s))) || car.s >= stopAt - 0.5) enqueue(car);
          break;
        }
        case "queued": {
          const idx = sum ? sum.lots[car.lot].incoming.indexOf(car.plate) : 0;
          glideTo(car, queuePoint(car.lot, 8 + Math.min(Math.max(idx, 0), QUEUE_SHOWN) * QUEUE_GAP), move);
          car.el.style.display = idx >= QUEUE_SHOWN ? "none" : "";
          break;
        }
        case "toWait":
          if (moveAlong(car, move)) {
            if (car.called) { car.called = false; driveToSpace(car); } else car.state = "waiting";
          }
          break;
        case "waiting": {
          const idx = line.has(car.plate) ? line.get(car.plate) : Infinity;
          const hide = idx >= WAIT_COLS * WAIT_ROWS;
          car.el.style.display = hide ? "none" : "";
          car.settled = hide || glideTo(car, waitPoint(idx), move * 0.5);
          if (hide) continue;
          break;
        }
        case "toStall":
          if (moveAlong(car, move * 0.7)) {
            car.state = "parked";
            car.leaveAt = isFocus() ? Infinity : stayFor(car);
            if (S.autoFollow === car.plate && !traceBusy()) S.autoFollow = null;
          }
          break;
        case "parked":
          if (car.leaveAt <= S.simTime && exits < 6) { exits++; requestExit(car); }
          continue; // parked cars don't move
        case "exitQ": {
          const idx = sum ? sum.lots[car.lot].outgoing.indexOf(car.plate) : 0;
          glideTo(car, exitPoint(car.lot, Math.max(idx, 0)), move * 0.7);
          break;
        }
        case "leaving":
          if (moveAlong(car, move)) { removeCar(car); continue; }
          break;
      }
      placeCar(car);
    }

    if (sum) {
      S.lots.forEach((_, i) => {
        S.inTimer[i] -= dtMin;
        S.outTimer[i] -= dtMin;
        if (!S.inBusy[i] && S.inTimer[i] <= 0 && sum.lots[i].incoming.length) {
          const head = S.cars.get(sum.lots[i].incoming[0]);
          if (!head || head.state === "queued") processGate(i);
        }
        if (!S.outBusy[i] && S.outTimer[i] <= 0 && sum.lots[i].outgoing.length) {
          const head = S.cars.get(sum.lots[i].outgoing[0]);
          const spot = exitPoint(i, 0);
          if (!head || (head.state === "exitQ" && Math.hypot(head.x - spot.x, head.y - spot.y) < 2)) processExitGate(i);
        }
      });
    }
  }

  // ---------- code panel ----------

  const traceBusy = () => !!S.trace.cur || S.trace.queue.length > 0;
  const stepMs = () => (isFocus() ? 1700 : 750) / speed();

  function receiveTrace(plate, steps) {
    if (!steps || !steps.length) return false;
    const T = S.trace;
    let take;
    if (S.follow) take = plate === S.follow;
    else if (S.autoFollow) take = plate === S.autoFollow;
    else take = !traceBusy();
    if (!take) return false;
    if (!S.follow) S.autoFollow = plate;
    if (T.queue.length > 6) T.queue.shift();
    T.queue.push({ plate, steps, idx: -1 });
    if (!T.cur) nextTrace();
    return true;
  }

  // the waiting list runs right after a car leaves, so its steps follow that car's steps.
  // 'shown' = the code panel is showing the car that left
  function showServeTrace(r, shown) {
    const steps = r.serveTrace, plates = r.served.map((s) => s.plate);
    if (!steps.length) return;
    if (plates.includes(S.follow)) { receiveTrace(S.follow, steps); return; }
    if (S.follow || !shown) return;
    S.autoFollow = null;
    S.trace.queue.push({ plate: plates[0] || "Waiting list", steps, idx: -1 });
    if (plates.length) S.autoFollow = plates[0];
  }

  function nextTrace() {
    const T = S.trace;
    T.cur = T.queue.shift() || null;
    T.timer = 0;
    if (!T.cur) {
      const c = S.autoFollow && S.cars.get(S.autoFollow);
      if (!c || !["drive", "enqueuing", "queued", "toStall"].includes(c.state)) S.autoFollow = null;
      renderFollow();
      return;
    }
    $("codeSteps").innerHTML = "";
    showStep(0);
  }

  function showStep(i) {
    const T = S.trace, cur = T.cur;
    cur.idx = i;
    const st = cur.steps[i];
    showCode(st.m, st.line);
    $("codeCaption").innerHTML = `<span class="cap-plate">${esc(cur.plate)}</span>${esc(st.text)}`;
    const li = document.createElement("li");
    li.textContent = st.text;
    li.className = "cur";
    const ol = $("codeSteps");
    ol.querySelectorAll(".cur").forEach((n) => n.classList.remove("cur"));
    ol.appendChild(li);
    ol.scrollTop = ol.scrollHeight;
    renderFollow();
    if (S.stepRun) { S.stepRun = false; S.running = false; renderPlay(); }
  }

  function advanceTrace(ms) {
    const T = S.trace;
    if (!T.cur) { if (T.queue.length) nextTrace(); return; }
    T.timer += ms;
    if (T.timer < stepMs()) return;
    T.timer = 0;
    if (T.cur.idx < T.cur.steps.length - 1) showStep(T.cur.idx + 1);
    else nextTrace();
  }

  const KEYWORDS = /\b(public|private|static|return|if|else|for|while|switch|case|break|default|try|catch|throw|new|null|true|false|int|boolean|void|String)\b/g;
  function highlight(line) {
    const ci = line.indexOf("//");
    const code = ci >= 0 ? line.slice(0, ci) : line, comment = ci >= 0 ? line.slice(ci) : "";
    let out = "", last = 0;
    const re = /"(?:[^"\\]|\\.)*"/g;
    let m;
    const kw = (s) => esc(s).replace(KEYWORDS, '<span class="k">$1</span>');
    while ((m = re.exec(code))) {
      out += kw(code.slice(last, m.index)) + `<span class="s">${esc(m[0])}</span>`;
      last = m.index + m[0].length;
    }
    out += kw(code.slice(last));
    if (comment) out += `<span class="c">${esc(comment)}</span>`;
    return out || " ";
  }

  function showCode(method, line) {
    const box = $("codeBox"), T = S.trace;
    const src = S.source && method ? S.source.methods[method] : null;
    if (!method) {
      box.querySelectorAll(".hl").forEach((n) => n.classList.remove("hl"));
      box.classList.toggle("dim", !!T.method);
      if (!T.method) {
        box.innerHTML = `<div class="code-empty">No code to show here: this step is the simulation deciding what happens next.</div>`;
        $("codeMeta").textContent = "Simulation";
      } else {
        $("codeMeta").textContent = "Simulation step (no code to show)";
      }
      return;
    }
    box.classList.remove("dim");
    if (!src) {
      box.innerHTML = `<div class="code-empty">Couldn't read the Java file, so only the captions are shown.</div>`;
      return;
    }
    if (T.method !== method) {
      T.method = method;
      box.innerHTML = src.lines.map((l, i) =>
        `<div class="ln" data-line="${src.start + i}"><span class="no">${src.start + i}</span><span class="tx">${highlight(l)}</span></div>`).join("");
    }
    $("codeMeta").textContent = `${src.file} · ${method}() · lines ${src.start}–${src.start + src.lines.length - 1}${line > 0 ? ` · now on line ${line}` : ""}`;
    box.querySelectorAll(".hl").forEach((n) => n.classList.remove("hl"));
    const row = box.querySelector(`[data-line="${line}"]`);
    if (row) {
      row.classList.add("hl");
      box.scrollTop = row.offsetTop - box.clientHeight / 3;
    }
  }

  function setFollow(plate) {
    S.follow = plate;
    S.autoFollow = null;
    S.trace.queue = S.trace.queue.filter((t) => !plate || t.plate === plate);
    S.cars.forEach((c) => c.el && placeCar(c));
    renderFollow();
    if (plate) addLog(`Following ${plate}`);
  }

  function renderFollow() {
    const who = S.follow || S.autoFollow;
    const car = who && S.cars.get(who);
    const desc = car ? `${car.type}, ${car.desig}${car.hc ? ", handicapped" : ""}${car.ev ? ", EV" : ""}` : "";
    $("codeFollow").innerHTML = who
      ? `${S.follow ? "Following" : "Showing"} <strong>${esc(who)}</strong>${desc ? ` (${esc(desc)})` : ""}`
      : "Showing the next car that does something. Click a car on the map to follow it.";
    $("simUnfollow").hidden = !S.follow;
  }

  // ---------- panels ----------

  function addLog(line) {
    S.log.unshift(line);
    if (S.log.length > 120) S.log.pop();
    S.logDirty = true;
  }

  function clock() {
    const day = Math.floor(S.simTime / 720) + 1, m = Math.floor(dayMin()) + 7 * 60;
    const h = Math.floor(m / 60), mm = String(m % 60).padStart(2, "0");
    return `Day ${day} · ${((h + 11) % 12) + 1}:${mm} ${h < 12 ? "AM" : "PM"}`;
  }

  function fullness(parked, size) {
    const p = parked / size;
    return p > 0.85 ? "bad" : p >= 0.5 ? "warn" : "ok";
  }

  const qChip = (plate) => {
    const c = S.cars.get(plate);
    return `<span class="qcar d-${c ? c.desig : "general"}" title="${esc(plate)}">${esc(plate)}</span>`;
  };
  function queueCell(list) {
    if (!list.length) return `<span class="muted">empty</span>`;
    const shown = list.slice(0, 4).map(qChip).join("");
    return `<span class="qrow"><span class="qfront">front →</span>${shown}${list.length > 4 ? `<span class="muted">+${list.length - 4}</span>` : ""}</span>`;
  }

  function renderPanels(force) {
    const sum = S.summary;
    $("simClock").textContent = clock();
    if (!sum) return;
    // parked cars aren't redrawn, so clear the blue circle here once a car isn't followed any more
    S.carLayer.querySelectorAll(".followed").forEach((n) => {
      if (n.dataset.plate !== S.follow && n.dataset.plate !== S.autoFollow) n.classList.remove("followed");
    });
    const st = sum.stats;
    let size = 0;
    S.lots.forEach((lot, i) => {
      const L = sum.lots[i];
      size += lot.size;
      lot.g.setAttribute("class", "lot sim-lot " + fullness(L.parked, lot.size));
      lot.countText.textContent = `${L.parked}/${lot.size}`;
      const extra = L.incoming.length - QUEUE_SHOWN;
      lot.badge.setAttribute("visibility", extra > 0 ? "visible" : "hidden");
      lot.badgeText.textContent = "+" + extra;
    });
    // stall fill comes from the cars we know are parked
    const taken = S.lots.map(() => new Set());
    S.cars.forEach((c) => { if (c.space != null && ["parked", "exitReq", "exitQ"].includes(c.state)) taken[c.lot].add(c.space); });
    S.lots.forEach((lot, i) => lot.cells.forEach((cell, s) => cell.classList.toggle("taken", taken[i].has(s))));

    $("simSummary").textContent = `${st.parkedNow} of ${size} spaces taken · ${STYLES[S.style].name}`;
    renderWaitingList(sum.waiting);
    const avgWait = S.waitedCars ? duration(S.waitedMin / S.waitedCars) : "–";
    const tiles = [
      ["Arrived", st.arrived], ["Parked now", st.parkedNow], ["Overflow to general", st.overflow],
      ["Redirected", st.redirected], ["Joined waiting list", st.joinedWaiting], ["Average wait", avgWait], ["Turned away", st.turnedAway], ["Left", st.left], ["Searches", st.searches]
    ];
    $("simMetrics").innerHTML = tiles.map(([l, v]) => `<div class="metric"><div class="m-label">${l}</div><div class="m-value">${v}</div></div>`).join("");
    $("simChecked").textContent = st.lastChecked ? `Last step checked ${st.lastChecked} spaces (${st.lastCheckedWhat}).` : "";

    const COUNTER = { student: "Student", faculty: "Faculty", visitor: "Visitor", service: "Service", handicap: "Handicap", general: "General" };
    $("simTable").innerHTML =
      `<tr><th>Lot</th><th>Incoming queue</th><th>Outgoing queue</th><th>Counters: filled / n</th></tr>` +
      sum.lots.map((L, i) => `<tr>
        <td><strong>Lot ${i + 1}</strong><div class="muted small">${L.parked}/${S.lots[i].size}</div></td>
        <td>${queueCell(L.incoming)}</td>
        <td>${queueCell(L.outgoing)}</td>
        <td><span class="counters">${SECTIONS.map((s) => {
          const x = L.sections[s];
          return `<span class="ctr${x.open === 0 && x.total ? " full" : ""}" title="filled${COUNTER[s]} / n${COUNTER[s]}Spaces">${chip(s)}${x.total - x.open}/${x.total}</span>`;
        }).join("")}</span></td></tr>`).join("");

    if (S.logDirty || force) {
      S.logDirty = false;
      $("simLog").innerHTML = S.log.length ? S.log.map((l) => `<li>${esc(l)}</li>`).join("") : `<li class="empty">Nothing yet.</li>`;
    }
  }

  const duration = (min) => (min < 60 ? Math.round(min) + " min" : (min / 60).toFixed(1) + " h");

  const WAIT_ROWS_LISTED = 12; // rows in the side panel
  function renderWaitingList(w) {
    const extra = w.count - WAIT_COLS * WAIT_ROWS;
    S.waitText.textContent = w.count ? w.count + (extra > 0 ? ` (+${extra} not shown)` : "") : "empty";
    $("simWaitCount").textContent = w.count ? `(${w.count})` : "";
    const rows = w.plates.slice(0, WAIT_ROWS_LISTED).map((plate, i) => {
      const c = S.cars.get(plate);
      const icons = c ? icon(c.type.toLowerCase()) + chip(c.desig) + (c.hc ? chip("handicap") : "") : "";
      const time = c && c.waitSince != null ? duration(S.simTime - c.waitSince) : "";
      return `<li><span class="w-pos">${i + 1}</span><span class="w-plate">${esc(plate)}</span><span class="w-icons">${icons}</span><span class="w-time">${time}</span></li>`;
    });
    if (w.count > rows.length) rows.push(`<li class="muted">and ${w.count - rows.length} more</li>`);
    $("simWaitList").innerHTML = rows.join("") || `<li class="muted">No one is waiting.</li>`;
  }

  function showLotTip(e, i) {
    const sum = S.summary;
    if (!sum) return;
    const L = sum.lots[i];
    const tip = $("simTip");
    tip.innerHTML = `<div class="tt-title">Lot ${i + 1}</div><div class="tt-grid">${SECTIONS.map((s) =>
      `<span class="tt-item${L.sections[s].open === 0 ? " zero" : ""}">${chip(s)}${L.sections[s].open}</span>`).join("")}</div>
      <div class="muted small tt-q">${L.incoming.length} waiting to enter · ${L.outgoing.length} waiting to leave</div>`;
    tip.hidden = false;
    const wrap = $("simWrap").getBoundingClientRect();
    let x = e.clientX - wrap.left + 16, y = e.clientY - wrap.top + 16;
    if (x + tip.offsetWidth > wrap.width - 8) x -= tip.offsetWidth + 32;
    if (y + tip.offsetHeight > wrap.height - 8) y -= tip.offsetHeight + 32;
    tip.style.left = Math.max(8, x) + "px";
    tip.style.top = Math.max(8, y) + "px";
  }

  function renderPlay() {
    const b = $("simPlay");
    b.innerHTML = `${icon(S.running ? "pause" : "play")}<span>${S.running ? "Pause" : "Play"}</span>`;
    b.setAttribute("aria-label", S.running ? "Pause the simulation" : "Play the simulation");
  }

  function renderStyle() {
    document.querySelectorAll('input[name="simStyle"]').forEach((r) => (r.checked = r.value === S.style));
    $("simRateRow").classList.toggle("off", isFocus());
    $("simStayRow").classList.toggle("off", isFocus());
  }

  function fillSlider(r) {
    r.style.setProperty("--fill", ((r.value - r.min) / (r.max - r.min)) * 100 + "%");
  }

  function renderSettings() {
    $("simSpeedOut").textContent = speed() + "×";
    $("simRateOut").textContent = $("simRate").value + " / hour";
    $("simStayOut").textContent = (+$("simStay").value).toFixed(1) + " h";
    $("simFillOut").textContent = $("simFill").value + "%";
    document.querySelectorAll("#view-sim input[type=range], #side-sim input[type=range]").forEach(fillSlider);
  }

  // ---------- loop and wiring ----------

  function frame(t) {
    const dt = Math.min(0.1, (t - (S.lastT || t)) / 1000);
    S.lastT = t;
    if (S.visible && S.ready) {
      const worldOn = S.running && !(isFocus() && traceBusy());
      if (worldOn) advanceWorld(dt);
      if (S.running) advanceTrace(dt * 1000);
      if (t - S.lastRender > 300) { S.lastRender = t; renderPanels(); }
    }
    requestAnimationFrame(frame);
  }

  function step() {
    const T = S.trace;
    if (S.stepRun) return; // already running to the next line of code
    if (S.running) { S.running = false; renderPlay(); }
    if (T.cur && T.cur.idx < T.cur.steps.length - 1) { showStep(T.cur.idx + 1); return; }
    if (T.cur || T.queue.length) { nextTrace(); if (S.trace.cur) return; }
    // nothing left to show: run until the next line of code appears
    S.stepRun = true;
    S.running = true;
    renderPlay();
  }

  function onShow(visible) {
    S.visible = visible;
    $("side-main").hidden = visible;
    $("side-sim").hidden = !visible;
    if (!visible && S.running) { S.running = false; renderPlay(); }
    if (visible && !S.ready && !S.loading) {
      S.loading = true;
      loadState(+$("simFill").value).finally(() => (S.loading = false));
    }
  }

  function init() {
    $("styleList").innerHTML = Object.entries(STYLES).map(([k, s]) => `
      <label class="style-opt"><input type="radio" name="simStyle" value="${k}"${k === S.style ? " checked" : ""}>
        <span><strong>${s.name}</strong><small>${s.desc}</small></span></label>`).join("");
    document.querySelectorAll('input[name="simStyle"]').forEach((r) => r.addEventListener("change", () => {
      S.style = r.value;
      if (isFocus() && S.speedIdx > 4) { S.speedIdx = 4; $("simSpeed").value = 4; }
      S.running = false;
      renderPlay();
      renderStyle();
      renderSettings();
      loadState(+$("simFill").value);
    }));
    $("simSpeed").addEventListener("input", () => { S.speedIdx = +$("simSpeed").value; renderSettings(); });
    ["simRate", "simStay", "simFill"].forEach((id) => $(id).addEventListener("input", renderSettings));
    $("simPlay").addEventListener("click", () => { S.running = !S.running; S.stepRun = false; renderPlay(); });
    $("simStep").addEventListener("click", step);
    $("simReset").addEventListener("click", () => { S.running = false; renderPlay(); loadState(+$("simFill").value); });
    $("simSearch").addEventListener("click", () => { if (S.ready) searchRandom(); });
    $("simUnfollow").addEventListener("click", () => setFollow(null));
    document.addEventListener("keydown", (e) => {
      if (!S.visible || e.target.closest("input, select, textarea")) return;
      if (e.key === " ") { e.preventDefault(); $("simPlay").click(); }
      if (e.key === "ArrowRight") { e.preventDefault(); step(); }
    });
    renderPlay();
    renderStyle();
    renderSettings();
    renderFollow();
    requestAnimationFrame(frame);
  }

  window.Sim = { onShow };
  init();
})();
