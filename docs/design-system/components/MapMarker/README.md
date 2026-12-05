# MapMarker

A point on the map whose shape tells its kind: stops are round dots, mobility points rounded squares, live vehicles a mode-icon circle with the line number attached.

**Use** for every point the map draws: stops, parking, bike sharing, car sharing, EV charging stations, bike boxes, e-bike sharing, live vehicles, journey endpoints and your position.

**The consumer provides** `id` (unique across stops, vehicles and points), `point`, `kind`, and as needed `label` (a vehicle's line number, a mobility point's live count), `mode`, `color` (a feed route colour, or grey for a mobility point with nothing usable), `bearing`, `stale`, `selected`, `highlighted` (a saved stop), `badge` (a mobility point's corner badge) and `alert` (a stop named by a service alert in force).

- **Stop**: a white dot ringed in its mode's colour (`mode-bus`, `mode-city-bus`; `mode-other` when the mode is unknown), growing with zoom; `map-stop-saved` fill when saved. On line, trip and journey maps the ring is the line colour.
- **Train or cable car station**: from zoom 15 a `size-map-station` disc in `mode-train` or `mode-cable-car` with the white `train` or `gondola_lift` icon and an `on-mobility` ring (3px `map-stop-saved` when saved); below 15 a dot with a 3.5px ring. A stop served by several modes shows the highest: train, cable car, tram, city bus, bus.
- **Stop with a service alert**: a `map-stop-alert` badge ringed in `on-mobility` on the marker's upper right edge, with a white "!" from zoom 15. Only alerts that name the stop itself.
- **Selected stop**: a 1.5px white gap and a 3px `on-surface` ring.
- **Mobility point**: a `size-map-tile` square at `radius-badge` in `mobility-parking`, `mobility-bike-sharing`, `mobility-car-sharing` or `mobility-charging`, with a white `local_parking`, `pedal_bike`, `directions_car` or `ev_station` icon and an `on-mobility` ring. A live count adds a corner pill from zoom 16; no pill means no live number. "0" is neutral (`on-surface-variant`), never the kind's colour.
- **Charging station**: the count is the free charging points. A DC point of 50 kW or more adds a 16px `mobility-badge` circle with an `on-mobility-badge` `bolt`, ringed in `on-mobility`, on the corner opposite the pill. When every point is out of order the tile turns `status-stale` grey and loses its count.
- **Bike boxes** (STA Bicibox): `mobility-bike-parking` with a bike inside a box - an outlined box with a heavier lid around `pedal_bike`, drawn because Material has no such icon (`.stt-boxed-bike`). The count is free boxes or depot places. A site the operator reports out of service turns `status-stale` grey without a count.
- **E-bike sharing**: `mobility-charging` with `electric_bike`, so it reads as one family with EV charging but never as a car charger. The count is e-bikes to rent. A station that is not in service (closed off season) turns `status-stale` grey without a count.
- **Live vehicle**: a `size-map-vehicle` circle on the position with the mode icon, a 24px tag with the line number in the mode's badge shape (regional bus `radius-full`, city bus `radius-badge`, train `radius-inner`), and a heading arrow outside the circle. A heading between 20° and 160° puts the tag on the left. Line numbers over six characters are shortened.
- **Not current**: `status-stale` grey, the `history` icon, no arrow.
- **Selected**: 36px with a 3px `on-surface` ring.
- **Your position** (`USER`): a 16px `map-user` dot with a 3px white ring, drawn above everything. An accuracy halo around it in true metres at every zoom (`map-user` at 12%, a 1px outline at 30%) and, when the compass reports, a 70° cone fading out from `map-user` at 60%, turned to true north. The dot follows every fix while the map is visible; the camera moves only on the locate button, which also steps through following you (dot centred, north up) and following your direction (map turned to the heading, tilted 45°, dot 62% down).
- Up to zoom 12 vehicles are dots and mobility points are hidden; station discs and the alert mark start at zoom 15. Drawing order: stops, mobility points, vehicles, your position.
- In the app the markers are bitmaps drawn by `core/map` `MarkerImages.kt`; this card is a web rendition.
