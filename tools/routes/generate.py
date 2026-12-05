#!/usr/bin/env python3
"""Generates the alert-engine simulation scenarios S1–S12 (docs/11-quality.md §2).

For every scenario it writes:
  <name>.gpx            1 Hz GPX 1.0 track with <speed> (m/s) and <course> (degrees)
  <name>.cameras.json   cameras in the server wire format plus average sections
  <name>.expected.json  events the engine must produce (times in seconds from the first point)

Expected times on straight roads come from the formulas in docs/03-alert-engine.md §3–5 applied
to the true route (not to GPS fixes), so the engine is checked against the spec, with ±2 s slack.
Run: python3 tools/routes/generate.py   (output goes next to this script)
"""
import json
import math
import os

OUT = os.path.dirname(os.path.abspath(__file__))
EARTH = 6_371_008.8
ORIGIN = (41.2700, 69.1500)  # Empty steppe west of Tashkent: no real camera nearby.
KMH = 3.6


def offset(point, bearing, dist):
    lat, lng = point
    a = math.radians(bearing)
    dlat = dist * math.cos(a) / EARTH
    dlng = dist * math.sin(a) / (EARTH * math.cos(math.radians(lat)))
    return (lat + math.degrees(dlat), lng + math.degrees(dlng))


class Route:
    """Polyline of straight legs and arcs, sampled by path distance."""

    def __init__(self, start=ORIGIN, bearing=90.0):
        self.start = start
        self.bearing0 = bearing
        self.legs = []  # (kind, length, data)

    def straight(self, length):
        self.legs.append(("line", length, None))
        return self

    def arc(self, radius, degrees, left):
        self.legs.append(("arc", radius * math.radians(degrees), (radius, degrees, left)))
        return self

    @property
    def length(self):
        return sum(leg[1] for leg in self.legs)

    def at(self, s):
        """(lat, lng, bearing) at path distance s."""
        point, bearing = self.start, self.bearing0
        for kind, length, data in self.legs:
            d = min(s, length)
            if kind == "line":
                point = offset(point, bearing, d)
            else:
                radius, _, left = data
                turn = math.degrees(d / radius) * (-1 if left else 1)
                chord = 2 * radius * math.sin(abs(math.radians(turn)) / 2)
                point = offset(point, bearing + turn / 2, chord)
                bearing = (bearing + turn) % 360
            s -= d
            if s <= 0:
                break
        return point[0], point[1], bearing % 360


def profile(route, kmh, stops=(), accel=2.78, extra_s=0.0):
    """1 Hz samples (t, s, v) at constant speed with optional stops [(s_stop, seconds)]."""
    cruise = kmh / KMH
    samples, t, s, v, dt = [], 0.0, 0.0, cruise, 0.01
    stops = list(stops)
    hold = 0.0
    next_sample = 0.0
    end = route.length + extra_s
    while s < end:
        if t >= next_sample - 1e-9:
            samples.append((round(t), s, v))
            next_sample += 1.0
        if hold > 0:
            hold -= dt
            v = 0.0
            if hold <= 0:
                stops.pop(0)
        elif stops and s + v * v / (2 * accel) >= stops[0][0] and v > 0:
            v = max(0.0, v - accel * dt)
            if v == 0.0:
                hold = stops[0][1]
        else:
            v = min(cruise, v + accel * dt)
        s += v * dt
        t += dt
    return samples


def gpx(route, samples, name, jump_every=None, gap=None):
    lines = ['<?xml version="1.0" encoding="UTF-8"?>',
             f'<gpx version="1.0" creator="ogoh tools/routes/generate.py"><trk><name>{name}</name><trkseg>']
    for t, s, v in samples:
        if gap and gap[0] < s < gap[1]:
            continue  # tunnel: no fixes at all
        lat, lng, bearing = route.at(min(s, route.length))
        if jump_every and t % jump_every == jump_every // 2:
            lat, lng = offset((lat, lng), 0.0, 200.0)
        stamp = f"2026-01-01T{t // 3600:02d}:{t // 60 % 60:02d}:{t % 60:02d}Z"
        course = f"<course>{bearing:.1f}</course>" if v > 0.5 else ""
        lines.append(f'<trkpt lat="{lat:.7f}" lon="{lng:.7f}"><time>{stamp}</time>'
                     f'<speed>{v:.3f}</speed>{course}<hdop>1.0</hdop></trkpt>')
    lines.append("</trkseg></trk></gpx>")
    return "\n".join(lines) + "\n"


def camera(cid, route, s, ctype="SPEED_FIXED", heading="road", limit=80, side=0.0):
    lat, lng, bearing = route.at(s)
    if side:
        lat, lng = offset((lat, lng), bearing - 90, side)  # side > 0: left of the road
    h = round(bearing) % 360 if heading == "road" else heading
    return [cid, ctype, round(lat, 7), round(lng, 7), h, limit, 0.9, "A", 0]


def look_ahead(v, ctype):
    base = min(max(v * 25, 300.0), 1200.0)
    extra = {"AVG_START": 300.0, "POLICE_POST": 300.0, "MOBILE_RADAR": 200.0}.get(ctype, 0.0)
    return base + extra


def straight_events(samples, cid, cam_s, ctype="SPEED_FIXED", limit=80, s_from=0.0):
    """03 §3–4 on a straight road: along = cam_s − s. Returns START, NEAR, OVER, PASSED."""
    events, matches, started, stage, over_fixes, over = [], 0, False, None, 0, False
    for t, s, v in samples:
        if s < s_from:
            continue
        along = cam_s - s
        moving = v * KMH >= 5
        if not started:
            reach = look_ahead(v, ctype) + v * 1.0
            matches = matches + 1 if moving and -15 < along <= reach else 0
            if matches >= 2:
                started = True
                stage = "NEAR" if along <= max(150, v * 8) else "APPROACH"
                events.append({"event": "START", "camera": cid, "t": t})
            continue
        if along < -30:
            events.append({"event": "PASSED", "camera": cid, "t": t})
            return events
        above = limit is not None and v * KMH > limit
        over_fixes = over_fixes + 1 if above else 0
        if not above:
            over = False
        if not over and over_fixes >= 2:
            over = True
            events.append({"event": "OVER", "camera": cid, "t": t})
        if stage == "APPROACH" and along <= max(150, v * 8):
            stage = "NEAR"
            events.append({"event": "NEAR", "camera": cid, "t": t})
    return events


def time_at(samples, s_target):
    return next(t for t, s, _ in samples if s >= s_target)


def write(name, route, samples, cameras, expected, sections=(), **gpx_args):
    with open(os.path.join(OUT, f"{name}.gpx"), "w") as f:
        f.write(gpx(route, samples, name, **gpx_args))
    with open(os.path.join(OUT, f"{name}.cameras.json"), "w") as f:
        json.dump({"cameras": cameras, "avg_sections": list(sections)}, f, indent=1)
        f.write("\n")
    expected.setdefault("events", [])
    expected["events"].sort(key=lambda e: (e.get("t", 1e9), e["camera"]))
    with open(os.path.join(OUT, f"{name}.expected.json"), "w") as f:
        json.dump(expected, f, indent=1, ensure_ascii=False)
        f.write("\n")


def main():
    east = lambda length: Route().straight(length)  # noqa: E731

    # S1: straight road, one camera, 70 km/h.
    r = east(2000)
    smp = profile(r, 70)
    write("s01_straight", r, smp, [camera(1, r, 1200)],
          {"title": "S1 To'g'ri yo'l, 1 kamera, 70 km/soat", "events": straight_events(smp, 1, 1200)})

    # S2: same road, camera watches the opposite direction.
    write("s02_opposite", r, smp, [camera(1, r, 1200, heading=270)],
          {"title": "S2 Qarama-qarshi yo'nalishdagi kamera: ogohlantirish yo'q"})

    # S3: camera on a parallel road 50 m to the side.
    write("s03_parallel", r, smp, [camera(1, r, 1200, side=50)],
          {"title": "S3 Parallel yo'ldagi kamera (50 m): ogohlantirish yo'q"})

    # S4: right turn 100 m before the camera.
    r4 = Route().straight(1100).arc(15, 90, left=False).straight(800)
    smp4 = profile(r4, 70)
    cam4 = Route().straight(1200).at(1200)
    ev4 = [e for e in straight_events(smp4, 1, 1200) if e["event"] != "PASSED"]
    turn_t = time_at(smp4, 1100 + 15 * math.pi / 2)
    ev4.append({"event": "CANCEL", "camera": 1, "t": turn_t + 2})
    write("s04_turn", r4, smp4, [[1, "SPEED_FIXED", round(cam4[0], 7), round(cam4[1], 7), 90, 80, 0.9, "A", 0]],
          {"title": "S4 Kameradan 100 m oldin o'ngga burilish: ovozsiz bekor", "events": ev4})

    # S5: GPS jumps of 200 m every 20 s; the camera sits where the jumps land.
    write("s05_jumps", r, smp, [camera(1, r, 1200, side=200)],
          {"title": "S5 GPS sakrashlari (200 m) har 20 s: soxta ogohlantirish yo'q"}, jump_every=20)

    # S6: 8 s tunnel that ends 50 m before the camera.
    v6 = 70 / KMH
    write("s06_tunnel", r, smp, [camera(1, r, 1200)],
          {"title": "S6 Tunnel 8 s, kamera tunneldan 50 m keyin: ogohlantirish uzilmaydi",
           "events": straight_events(smp, 1, 1200)}, gap=(1150 - 8 * v6, 1150))

    # S7: 5 km average-speed section, limit 70, driven at 75.
    r7 = east(6600)
    smp7 = profile(r7, 75)
    ev7 = straight_events(smp7, 1, 1000, "AVG_START", 70) + straight_events(smp7, 2, 6000, "AVG_END", 70)
    passed_start = next(e["t"] for e in ev7 if e["event"] == "PASSED" and e["camera"] == 1)
    passed_end = next(e["t"] for e in ev7 if e["event"] == "PASSED" and e["camera"] == 2)
    ev7 += [{"event": "AVG_START", "camera": 1, "t": passed_start},
            {"event": "AVG_OVER", "camera": 1, "t": passed_start + 5},
            {"event": "AVG_END", "camera": 2, "t": passed_end}]
    check_t = passed_start + 100
    v7 = 75 / KMH
    driven = v7 * 100
    allowed = (5000 - driven) / (5000 / (70 / KMH) - 100) * KMH
    write("s07_average", r7, smp7,
          [camera(1, r7, 1000, "AVG_START", limit=70), camera(2, r7, 6000, "AVG_END", limit=70)],
          {"title": "S7 O'rtacha tezlik uchastkasi 5 km, chegara 70, o'rtacha 75", "events": ev7,
           "average": [{"t": check_t, "averageKmh": 75.0, "allowedKmh": round(allowed, 1),
                        "remainingM": round(5000 - driven), "tolerance": 1.5}]},
          sections=[[1, 1, 2, 5000, 70]])

    # S8: two cameras 60 m apart: one group, one announcement.
    ev8 = straight_events(smp, 1, 1200)
    for e in ev8:
        if e["event"] == "START":
            e["group"] = 2
    ev8 += [e for e in straight_events(smp, 2, 1260) if e["event"] == "PASSED"]
    write("s08_pair", r, smp, [camera(1, r, 1200), camera(2, r, 1260)],
          {"title": "S8 2 kamera 60 m oraliqda: bitta guruh", "events": ev8})

    # S9: 3 minutes at a traffic light 200 m before a red-light camera.
    r9 = east(1200)
    smp9 = profile(r9, 50, stops=[(400, 180)])
    ev9 = straight_events(smp9, 1, 600, "RED_LIGHT")
    stand = [t for t, s, v in smp9 if v == 0]
    write("s09_traffic_light", r9, smp9, [camera(1, r9, 600, "RED_LIGHT")],
          {"title": "S9 Svetofor oldida 3 daqiqa: yangi ogohlantirish yo'q, mavjudi muzlatilgan",
           "events": ev9,
           "present": [{"camera": 1, "t": stand[10]}, {"camera": 1, "t": stand[-5]}]})

    # S10: highway at 120 km/h, limit 100: announced from at least 800 m.
    r10 = east(3000)
    smp10 = profile(r10, 120)
    write("s10_highway", r10, smp10, [camera(1, r10, 2010, limit=100)],
          {"title": "S10 120 km/soat magistral: APPROACH ≥ 800 m dan",
           "events": straight_events(smp10, 1, 2010, limit=100),
           "minStartDistanceM": 800})

    # S11: camera on the approach to a roundabout; full lap and back out the same road.
    r11 = Route().straight(800).arc(5, 90, left=False).arc(40, 360, left=True).arc(5, 90, left=False)
    r11.straight(600)
    smp11 = profile(r11, 40)
    write("s11_roundabout", r11, smp11, [camera(1, r11, 760, limit=60)],
          {"title": "S11 Aylana yo'l oldidagi kamera: faqat kirish yo'nalishida",
           "events": straight_events(smp11, 1, 760, limit=60)})

    # S12: two-way camera, U-turn after it and back: a second alert.
    r12 = Route().straight(1000).arc(6, 180, left=True).straight(1000)
    smp12 = profile(r12, 40)
    back = 1000 + 6 * math.pi + 400
    ev12 = straight_events(smp12, 1, 600, limit=60)
    ev12 += straight_events(smp12, 1, back, limit=60, s_from=1000 + 6 * math.pi)
    write("s12_u_turn", r12, smp12, [camera(1, r12, 600, heading=None, limit=60)],
          {"title": "S12 U-burilish va qaytish: qayta ogohlantirish", "events": ev12})


if __name__ == "__main__":
    main()
