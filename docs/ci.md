# Continuous Integration

The GitHub Actions workflow runs on pushes and pull requests to `main`, and can also be started manually from the Actions tab.

## Jobs
- `admin-build`: installs the Next.js dependencies and runs a production build.
- `android-build`: uses the Android SDK already installed on the GitHub Ubuntu runner, installs Android 35 platform/build tools, then builds both debug APK variants.

## Known runner compatibility note
The Android SDK setup action previously attempted to install the retired SDK package named `tools`, causing the Android job to stop before Gradle ran. The workflow now uses the runner's preinstalled command-line tools directly.

A CI run on the earlier workflow revision confirmed the Admin production build passed. The Android build itself has not yet been confirmed successful; the corrected workflow must complete its next run before APK build status can be claimed.
