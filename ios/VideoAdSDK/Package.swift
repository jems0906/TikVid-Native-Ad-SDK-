// swift-tools-version: 5.9
// The swift-tools-version declares the minimum version of Swift required to build this package.

import PackageDescription

let package = Package(
    name: "VideoAdSDK",
    platforms: [
        .iOS(.v14),
        .macOS(.v11)
    ],
    products: [
        // Products define the executables and libraries a package produces, making them visible to other packages.
        .library(
            name: "VideoAdSDK",
            targets: ["VideoAdSDK"])
    ],
    dependencies: [
        // Dependencies declare other packages that this package depends on.
        // Add any external dependencies here
    ],
    targets: [
        // Targets are the basic building blocks of a package, defining a module or a test suite.
        .target(
            name: "VideoAdSDK",
            dependencies: [],
            path: "Sources/VideoAdSDK",
            resources: [
                // Add any resource files here if needed
            ],
            cSettings: [
                .define("VIDEOADSSDK_VERSION", to: "\"1.0.0\""),
                .define("TARGET_OS_IOS", to: "1"),
            ],
            swiftSettings: [
                .define("VIDEOADSSDK_SWIFT"),
                .enableUpcomingFeature("BareSlashRegexLiterals"),    // Swift 5.7+
                .enableUpcomingFeature("ConciseMagicFile"),          // Swift 5.8+
                .enableExperimentalFeature("StrictConcurrency"),     // Swift 5.9+
            ]
        ),
        .testTarget(
            name: "VideoAdSDKTests",
            dependencies: ["VideoAdSDK"],
            path: "Tests/VideoAdSDKTests"
        )
    ]
)