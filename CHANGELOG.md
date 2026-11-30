# Changelog

All notable changes to the artnet2view project will be documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [0.12.0-SNAPSHOT] - unreleased

### Added
- **Real 3D SpotLight Sources**: Added physical `javafx.scene.SpotLight` illumination to each fixture head, illuminating the stage floor, trusses, and 3D objects with actual diffuse and specular reflections synchronized to DMX.
- **Floor-Plane Beam Clipping**: Volumetric light beams now dynamically stop at the stage floor plane ($Y = 0.0\,\text{m}$) without penetrating into the ground.
- **Luminous Floor Spot Projection**: Realistic projection spot rendered directly on the stage floor surface reflecting dimmer, RGBWA color mixing, and strobe.
- **CAD Zoom to Mouse Cursor**: Smooth zooming directly anchors the 3D focus plane under the mouse cursor.
- **Amber Channel Color Mixing**: Added native 3D viewport rendering and dimmer calculation for `ChannelType.AMBER` in `Fixture3DNode`.
- **Sporthalle U-Truss Template**: Built-in 13m x 4.5m U-truss hall rig template with 8x Cameo Flat Pro 7 (5CH RGBWA mode) mounted on the side arms (`sporthalle_u_traverse.a2v`).

### Changed
- **Classic CAD Orbit Navigation**: Preserved standard central CAD viewport orbit navigation.

---

## [0.11.0-SNAPSHOT] - unreleased

### Added
- **Maven Repository Integration**: Full deployment and distribution support for public Maven repository (`https://maven.root1.de`).
- **In-App Maven & Timestamp Updater**: Dynamic resolution of releases and development snapshots with timestamp comparison and Markdown changelog viewer.
- **Dual-Channel Update Selection**: In-app switching between stable Releases and rolling development Snapshots.

---

## [0.10.0] - 2026-11-29

### Added
- **CAD Camera Navigation**: Orbit, pan, and zoom camera navigation for complex 3D stage rigs.
- **Selection Deletion**: Instant deletion of selected fixtures and trusses.
- **Performance Optimization**: Zero-lag rendering for high-frequency Art-Net DMX streams.
