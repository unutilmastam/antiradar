#!/usr/bin/env python3
"""Writes the OGOH MapLibre styles (docs/07-screens.md §7) for both themes.

Monochrome brand map on OpenMapTiles vector tiles (OpenFreeMap, docs/01 §2.4.1): no POI, no
relief; roads, water, place and road names, 3D buildings from zoom 15. The app adds the camera,
cluster and user layers on top at runtime. `{{TILES_URL}}` is replaced by the app (01 §2.4.1:
the tile source must be switchable without an app update).

Run: python3 tools/map/generate_styles.py
"""
import json
import os

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "android", "feature", "map",
                   "src", "main", "assets", "map")
FONT = ["Noto Sans Regular"]

THEMES = {
    "dark": {
        "land": "#0A0C0F", "water": "#0E141B", "park": "#0C1012", "road": "#252A31", "major": "#323843",
        "casing": "#0A0C0F", "rail": "#1A1E24", "building": "#14171C", "building_top": "#1B1F25",
        "boundary": "#2E353F", "label": "#6B7480", "label_halo": "#0A0C0F", "water_label": "#3C4A5A",
        "cluster": "#12151A", "cluster_border": "#2E353F", "cluster_text": "#EDF0F3",
    },
    "light": {
        "land": "#F2F3F5", "water": "#CCD7E2", "park": "#E8ECE8", "road": "#FFFFFF", "major": "#FFFFFF",
        "casing": "#D3D8DE", "rail": "#D7DBE0", "building": "#E3E6EA", "building_top": "#D9DDE2",
        "boundary": "#B9C0C8", "label": "#59626E", "label_halo": "#F2F3F5", "water_label": "#7D8FA3",
        "cluster": "#FFFFFF", "cluster_border": "#C8CDD3", "cluster_text": "#0E1116",
    },
}

# Image ids drawn by MapImages (core/designsystem) and source ids filled by :feature:map.
SECTOR_IMAGE = "ogoh-sector"
USER_IMAGE = "ogoh-user"
EMPTY = {"type": "FeatureCollection", "features": []}
NOT_CLUSTER = ["!", ["has", "point_count"]]

MAJOR = ["motorway", "trunk", "primary"]
MINOR = ["secondary", "tertiary"]
STREET = ["minor", "service", "track"]


def width(stops):
    return ["interpolate", ["exponential", 1.5], ["zoom"], *[v for pair in stops for v in pair]]


def road(layer_id, classes, color, stops, minzoom=0):
    return {
        "id": layer_id, "type": "line", "source": "openmaptiles", "source-layer": "transportation",
        "minzoom": minzoom,
        "filter": ["all", ["match", ["get", "class"], classes, True, False], ["!=", ["get", "brunnel"], "tunnel"]],
        "layout": {"line-cap": "round", "line-join": "round"},
        "paint": {"line-color": color, "line-width": width(stops)},
    }


def overlay_layers(c):
    always = {"icon-allow-overlap": True, "icon-ignore-placement": True}
    return [
        {"id": "camera-sector", "type": "symbol", "source": "cameras", "minzoom": 13,
         "filter": ["all", NOT_CLUSTER, ["has", "heading"]],
         "layout": {"icon-image": SECTOR_IMAGE, "icon-rotate": ["get", "heading"],
                    "icon-rotation-alignment": "map", "icon-pitch-alignment": "map", **always}},
        {"id": "camera-cluster", "type": "circle", "source": "cameras", "filter": ["has", "point_count"],
         "paint": {"circle-color": c["cluster"], "circle-stroke-color": c["cluster_border"], "circle-stroke-width": 1,
                   "circle-radius": ["step", ["get", "point_count"], 14, 20, 18, 100, 22]}},
        {"id": "camera-cluster-count", "type": "symbol", "source": "cameras", "filter": ["has", "point_count"],
         "layout": {"text-field": ["get", "point_count_abbreviated"], "text-font": FONT, "text-size": 12,
                    "text-allow-overlap": True},
         "paint": {"text-color": c["cluster_text"]}},
        {"id": "camera-marker", "type": "symbol", "source": "cameras", "filter": NOT_CLUSTER,
         "layout": {"icon-image": ["get", "icon"], **always}},
        {"id": "user", "type": "symbol", "source": "user",
         "layout": {"icon-image": USER_IMAGE, "icon-rotate": ["coalesce", ["get", "heading"], 0],
                    "icon-rotation-alignment": "map", "icon-pitch-alignment": "map", **always}},
    ]


def style(name, c):
    layers = [
        {"id": "background", "type": "background", "paint": {"background-color": c["land"]}},
        {"id": "park", "type": "fill", "source": "openmaptiles", "source-layer": "park",
         "paint": {"fill-color": c["park"]}},
        {"id": "water", "type": "fill", "source": "openmaptiles", "source-layer": "water",
         "filter": ["!=", ["get", "brunnel"], "tunnel"], "paint": {"fill-color": c["water"]}},
        {"id": "waterway", "type": "line", "source": "openmaptiles", "source-layer": "waterway", "minzoom": 10,
         "paint": {"line-color": c["water"], "line-width": width([(10, 0.5), (18, 4)])}},
        {"id": "boundary-country", "type": "line", "source": "openmaptiles", "source-layer": "boundary",
         "filter": ["all", ["==", ["get", "admin_level"], 2], ["!=", ["get", "maritime"], 1]],
         "paint": {"line-color": c["boundary"], "line-width": width([(3, 0.6), (10, 1.5)])}},
        {"id": "rail", "type": "line", "source": "openmaptiles", "source-layer": "transportation", "minzoom": 12,
         "filter": ["==", ["get", "class"], "rail"],
         "paint": {"line-color": c["rail"], "line-width": width([(12, 0.5), (18, 2)])}},
        road("road-street-casing", STREET, c["casing"], [(13, 1.5), (18, 14)], minzoom=13),
        road("road-street", STREET, c["road"], [(13, 0.8), (18, 11)], minzoom=13),
        road("road-minor-casing", MINOR, c["casing"], [(8, 1), (18, 22)], minzoom=8),
        road("road-minor", MINOR, c["road"], [(8, 0.6), (18, 18)], minzoom=8),
        road("road-major-casing", MAJOR, c["casing"], [(5, 1), (18, 30)]),
        road("road-major", MAJOR, c["major"], [(5, 0.6), (18, 26)]),
        {"id": "building-3d", "type": "fill-extrusion", "source": "openmaptiles", "source-layer": "building",
         "minzoom": 15,
         "paint": {
             "fill-extrusion-color": c["building"],
             "fill-extrusion-height": ["interpolate", ["linear"], ["zoom"], 15, 0, 16,
                                       ["coalesce", ["get", "render_height"], 6]],
             "fill-extrusion-base": ["coalesce", ["get", "render_min_height"], 0],
             "fill-extrusion-opacity": 0.85,
         }},
        {"id": "road-name", "type": "symbol", "source": "openmaptiles", "source-layer": "transportation_name",
         "minzoom": 14,
         "layout": {"symbol-placement": "line", "text-field": ["coalesce", ["get", "name:latin"], ["get", "name"]],
                    "text-font": FONT, "text-size": 11, "text-max-angle": 30},
         "paint": {"text-color": c["label"], "text-halo-color": c["label_halo"], "text-halo-width": 1.5}},
        {"id": "water-name", "type": "symbol", "source": "openmaptiles", "source-layer": "water_name",
         "layout": {"text-field": ["coalesce", ["get", "name:latin"], ["get", "name"]], "text-font": FONT,
                    "text-size": 11},
         "paint": {"text-color": c["water_label"], "text-halo-color": c["label_halo"], "text-halo-width": 1}},
        {"id": "place", "type": "symbol", "source": "openmaptiles", "source-layer": "place",
         "filter": ["match", ["get", "class"], ["city", "town", "village", "suburb"], True, False],
         "layout": {
             "text-field": ["coalesce", ["get", "name:latin"], ["get", "name"]], "text-font": FONT,
             "text-size": ["match", ["get", "class"], "city", 15, "town", 13, 11],
             "symbol-sort-key": ["get", "rank"],
         },
         "paint": {"text-color": c["label"], "text-halo-color": c["label_halo"], "text-halo-width": 1.5}},
    ]
    layers += overlay_layers(c)
    return {
        "version": 8,
        "name": f"OGOH {name}",
        "metadata": {"generator": "tools/map/generate_styles.py"},
        "sources": {
            "openmaptiles": {"type": "vector", "url": "{{TILES_URL}}"},
            # Markers cluster below zoom 13 (07 §7).
            "cameras": {"type": "geojson", "data": EMPTY, "cluster": True, "clusterMaxZoom": 12, "clusterRadius": 48},
            "user": {"type": "geojson", "data": EMPTY},
        },
        "glyphs": "https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf",
        "layers": layers,
    }


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, colors in THEMES.items():
        with open(os.path.join(OUT, f"ogoh-{name}.json"), "w") as f:
            json.dump(style(name, colors), f, indent=1)
            f.write("\n")


if __name__ == "__main__":
    main()
