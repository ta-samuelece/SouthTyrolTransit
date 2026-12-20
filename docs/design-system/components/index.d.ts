// South Tyrol Transit - the Compose components' parameters, written as TypeScript for reference.
// The app is Jetpack Compose (core/designsystem, app/.../feature/common); these are docs, not a web API.

export type TransportMode = "TRAIN" | "BUS" | "CITY_BUS" | "CABLE_CAR" | "FUNICULAR" | "TRAM" | "ON_DEMAND" | "WALK" | "OTHER";
export type ServiceState = "SCHEDULED" | "CANCELLED" | "SKIPPED" | "ADDED";
export type Freshness = "LIVE" | "SCHEDULED" | "STALE" | "UNAVAILABLE";

/** Line identity: mode-specific shape + icon + contrast-checked colours. */
export interface LineBadgeProps { name: string; mode: TransportMode; color?: number; textColor?: number; showIcon?: boolean; large?: boolean }
/** Mode glyph inside a 40px expressive shape, for list leading content. */
export interface ModeGlyphProps { mode: TransportMode; color?: number }
/** The departure hero number with the clock time underneath. */
export interface CountdownProps { scheduled: Date; predicted?: Date; state: ServiceState; freshness: Freshness; now: Date; style?: "time-display" | "time-hero" | "time-large" | "time-medium" }
/** "+4", "−1", "On time" or a cancellation pill. */
export interface DelayLabelProps { delaySeconds?: number; state: ServiceState; freshness: Freshness }
/** A status word with an optional icon on a 14% tint of its colour. */
export interface StatusPillProps { text: string; color: string; icon?: string }
/** The data-freshness pill. */
export interface FreshnessIndicatorProps { freshness: Freshness; fetchedAt?: Date; now: Date; extra?: string; compact?: boolean }
/** Inline banner for offline, stale or partial data. */
export interface StatusBannerProps { text: string; kind?: "INFO" | "WARNING" | "ERROR"; icon?: string; action?: string; onAction?: () => void; visible?: boolean }
/** List section title in primary. */
export interface SectionHeaderProps { text: string; trailing?: unknown }
/** Empty or error state. */
export interface MessageStateProps { title: string; body?: string; icon?: string; action?: string; onAction?: () => void; isError?: boolean }
/** Connected toggle group for one choice among a few. */
export interface ConnectedToggleGroupProps<T> { options: T[]; selected: T; onSelect: (option: T) => void; label: (option: T) => string; icon?: (option: T) => string | undefined; uncheckedContainerColor?: string; equalWidth?: boolean }
/** The hero of a stop board. */
export interface NextDepartureCardProps { departure: unknown; now: Date; onClick?: () => void; joined?: boolean }
/** One departure in a grouped list. */
export interface DepartureRowProps { departure: unknown; now: Date; index: number; count: number; onClick?: () => void }
/** GTFS bikes_allowed; UNKNOWN draws nothing. */
export type Bikes = "UNKNOWN" | "ALLOWED" | "NOT_ALLOWED";
/** A fact about a run as a small pill: icon (or custom leading content) and short text on a container. */
export interface InfoPillProps { text: string; container: string; icon?: string; leading?: unknown }
/** pedal_bike, crossed out when not allowed; the cut is drawn in the surface colour it sits on. */
export interface BikeIconProps { allowed: boolean; tint?: string; background?: string }
/** "Bikes allowed" / "No bikes" as an InfoPill; nothing for UNKNOWN. */
export interface BikesPillProps { bikes: Bikes; container: string }
/** Centred tonal button for paging a list in time. */
export interface PageButtonProps { label: string; icon: string; onClick: () => void; enabled?: boolean }
export type MarkerKind = "STOP" | "VEHICLE" | "PARKING" | "BIKE_SHARING" | "CAR_SHARING" | "CHARGING" | "ORIGIN" | "DESTINATION" | "USER" | "ALERT";
/** A point on the map (core/map MapMarker): stops are circles, mobility points tiles, vehicles a mode-icon circle with a line tag. */
export interface MapMarkerProps { id: string; point: { latitude: number; longitude: number }; kind: MarkerKind; label?: string; mode?: TransportMode; color?: number; bearing?: number; stale?: boolean; selected?: boolean; highlighted?: boolean; badge?: boolean }
export type ChargingStatus = "FREE" | "IN_USE" | "OUT_OF_ORDER" | "UNKNOWN";
export type ConnectorType = "CCS" | "TYPE_2" | "CHADEMO" | "TYPE_1" | "DOMESTIC" | "OTHER";
/** One connector type, power and cable at a charging station, with each point's status (app/.../feature/map/ChargingSheet.kt). */
export interface ChargingPointGroupProps { connector?: { type: ConnectorType; powerKw?: number; dc: boolean; cable?: boolean }; statuses: ChargingStatus[]; index: number; count: number }
/** The twelve icons a place of your own can carry; Home and Work have their own. */
export type PlaceIcon = "star" | "heart" | "school" | "sport" | "shopping" | "food" | "doctor" | "mountains" | "person" | "theatre" | "station" | "pin";
/** A saved place on the Plan screen (app/.../feature/planner/PlannerScreen.kt): glyph, name, place; tap plans from your location, long press opens Arrive here / Start from here. */
export interface PlaceCardProps { label: string; placeName: string; slot: "HOME" | "WORK" | "OTHER"; icon?: PlaceIcon; onClick: () => void; onArrive: () => void; onStartHere: () => void }
/** The outlined card that ends the places row. */
export interface AddPlaceCardProps { onClick: () => void }
/** The round 40px glyph of a saved place, on cards and in lists (app/.../feature/common/Places.kt). */
export interface PlaceGlyphProps { slot: "HOME" | "WORK" | "OTHER"; icon?: PlaceIcon }
export type VehicleMarker = "NONE" | "BEFORE_STOP" | "AT_STOP";
/** One stop on a run's timeline: time column, rail with dot (dashed before boarding), name, note, platform and delay (app/.../feature/common/StopTimeline.kt). */
export interface StopTimelineRowProps { stop: unknown; first: boolean; last: boolean; passed: boolean; next: boolean; color: number; vehicle: VehicleMarker; mode: TransportMode; estimated: boolean; onClick: () => void; note?: string; live?: boolean; distance?: string; dashedAbove?: boolean; dashedBelow?: boolean; marked?: boolean }
/** A planner leg's stops: first and last with a "N stops · 32 min" pill between; `before` adds the run before boarding behind a row that says where the vehicle is. */
export interface LegStopsProps { leg: unknown; now: Date; expanded: boolean; onToggle?: () => void; onStop: (stationKey: string) => void; nextNote?: string; lastNote?: string; live?: boolean; before?: unknown; beforeStale?: boolean }
/** The followed journey or ride, minimised under the navigation bar (app/.../feature/follow/JourneyStrip.kt). One button; dark in every theme, error when off plan or cancelled. */
export interface JourneyStripProps { view?: unknown; onOpen: () => void }
export interface RideStripProps { ride: unknown; view?: unknown; onOpen: () => void }
/** The top of a tab's main view (core/designsystem TopLip.kt): title between two 48px icon buttons on secondary-container, the page below as a surface sheet with 28px top corners. The title slides up when titleLevel rises, down when it falls; expandedContent opens inside the lip and pushes the sheet down. */
export interface TopLipProps { title: string; titleLevel?: number; start: unknown; end: unknown; expanded?: boolean; onDismiss?: () => void; modal?: boolean; lipContentGap?: number; lipContent?: unknown; expandedContent?: unknown; content: unknown }
/** The top of the journey, following, stop and trip screens (app/.../feature/common/MapLip.kt): the map under the status bar with the back button and an end slot on it, the page as a surface sheet with 28px corners and a drag handle. Closed, a still 110px strip; open, 65% of the page and live; scrolling the list covers it with a header showing `title`. */
export interface MapLipPageProps { map: unknown; listState: unknown; title?: unknown; onBack?: () => void; end?: unknown; content: unknown }
/** One card of the Alerts lip (app/.../feature/alerts/AlertsScreen.kt): how many saved lines or stops are affected now and coming up; a toggle for its filter; slims to one line while the list scrolls. */
export interface AlertDashboardProps { label: string; affected: number; total: number; later: number; selected: boolean; compact: boolean; onToggle: () => void; marks: unknown }
/** The names a release's highlight cards may use (docs/release-notes/icons.txt); an unknown name shows sparkle. */
export type WhatsNewIcon = "sparkle" | "place" | "bus" | "train" | "map" | "layers" | "route" | "bike" | "walk" | "car" | "search" | "star" | "notification" | "alert" | "widget" | "language" | "speed" | "download" | "fix" | "palette" | "ticket" | "schedule";
/** The update offer as a bottom sheet (app/.../update/UpdateUi.kt, app/.../whatsnew/WhatsNewSheet.kt): fixed hero and buttons, highlight cards or plain notes scrolling between them. */
export interface UpdateSheetProps { state: "AVAILABLE" | "DOWNLOADING" | "READY" | "FAILED"; version: string; installedVersion: string; published?: Date; preview?: boolean; highlights: { icon: WhatsNewIcon; title: string; body: string }[]; notes: string; error?: string; onUpdate: () => void; onLater: () => void; onSkip: () => void; onCancel: () => void; onInstall: () => void; onRetry: () => void; onOpenPage: () => void }
/** One choice among a few values as one button (core/designsystem CycleButton.kt): label and cycle icon on top, the value under; a tap moves to the next option, wrapping. Press bounce, half-turn icon, sliding value. */
export interface CycleButtonProps<T> { label: string; options: T[]; selected: T; onSelect: (option: T) => void; valueLabel: (option: T) => string; description?: string; containerColor?: string }
/** Expressive morphing loading indicator. */
export interface TransitLoadingProps { contained?: boolean }
/** The three top-level tabs. */
export type TopLevel = "PLAN" | "MAP" | "ALERTS";
/** The optional floating navigation bar (app/.../ui/FloatingNavPill.kt): a 64px pill, all labels shown, the selected tab in a secondary-container pill. Off by default; wide screens keep the rail. */
export interface FloatingNavPillProps { selected: TopLevel; onSelect: (tab: TopLevel) => void }
/** A frosted modal bottom sheet (core/designsystem FlyoutBlur.kt TransitModalBottomSheet): ModalBottomSheet's parameters, with an 86% container, a 16% scrim, a 12px blur behind and see-through surface-container roles inside while system blur is on. */
export interface TransitModalBottomSheetProps { onDismissRequest: () => void; sheetState?: unknown; containerColor?: string; scrimColor?: string; dragHandle?: unknown; content: unknown }
/** Frosted content of a dialog (FlyoutSurfaces): the surface-container roles at 50% while blurred; unchanged when blur is off. */
export interface FlyoutSurfacesProps { blurred?: boolean; content: unknown }
