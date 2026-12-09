// swift-tools-version:5.9
import PackageDescription

let package = Package(
    name: "PhoneKeyKit",
    platforms: [.iOS(.v15), .macOS(.v12)],
    products: [
        .library(name: "HangulCore", targets: ["HangulCore"]),
        .library(name: "PhoneKeyHID", targets: ["PhoneKeyHID"]),
    ],
    targets: [
        // Hangul → 두벌식 keys and the editor/receiver sync; mirrors android/core.
        .target(name: "HangulCore"),
        // HID reports, on-screen key and trackpad logic, and the Bluetooth LE HID peripheral.
        .target(name: "PhoneKeyHID", dependencies: ["HangulCore"]),
        .testTarget(name: "HangulCoreTests", dependencies: ["HangulCore"]),
        .testTarget(name: "PhoneKeyHIDTests", dependencies: ["PhoneKeyHID"]),
    ]
)
