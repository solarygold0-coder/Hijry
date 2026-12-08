# Design themes — 5.4

Five persisted stable design IDs under the existing application preferences, key design_theme. Missing/unknown IDs fall back to emerald. Appearance system/light/dark remains independent of the design, giving ten light/dark variants. Selection commits successfully before applying; failure remains visible. No Activity recreation or selection of a date is triggered by changing design.

Emerald: green rounded cards, standard bottom navigation. Royal: navy/gold cut-corner frames with top navigation and serif headings. Paper: warm, flat rectangular panels, serif typography, lightly ruled backdrop and text-only bottom navigation. Aurora: violet rounded elevated cards, decorative static backdrop and floating pill navigation. Minimal: neutral palette, square outlined cards, concise icon navigation and selected indicator.

Settings includes an illustrated thumbnail for each and selected state. Explicit card and surface shapes in all Compose screens now use design shapes; common card wrapper provides design-specific borders/elevation/fill. Button and dialog shapes derive from Material theme. Calendar wheels preserve their horizontal layout, width fitting and number size. Native widget and alarm activities/services, weather sources and notification logic unchanged. No new permissions, network requests or libraries. Colors are explicit so wallpaper dynamic colors do not erase a selected theme. No continuous decorative animations.

Validation: existing 130 JVM tests, release build and lint. Native widget/icon/signing identity and non-UI date/appointment/weather sources compared to 5.3. No physical-device visual or interaction test performed.
