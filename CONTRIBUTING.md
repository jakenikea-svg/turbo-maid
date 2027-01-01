# Contributing to TurboMaid

Thanks for helping improve TurboMaid. The app is offline by design: do not add
analytics, advertising, network permissions, or telemetry without an explicit
privacy review.

## Setup

Install JDK 17 and Gradle 8.9, then run:

```bash
gradle test
gradle assembleDebug
```

## Safety rules

- Never delete files under Android system folders.
- Revalidate every deletion against the live filesystem.
- Keep scanning, hashing, and deletion local to the device.
- Add a regression test before changing scanner or duplicate-detection behavior.
- Do not commit device images, personal files, keystores, or secrets.

## Pull requests

Include the test command and result, the APK build result when available, and any
behavior you could not verify on a physical device.
