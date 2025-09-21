# Memory App - Appium + Cucumber (Java)

Prerequisites
- Java 17+
- Maven 3.9+
- Appium Server 2.x running locally
- ANDROID_HOME, emulator or real device connected

Environment variables (defaults shown)
- `APPIUM_SERVER_URL` = `http://127.0.0.1:4723/wd/hub`
- `DEVICE_NAME` = `Android Emulator`
- `PLATFORM_VERSION` = optional
- `UDID` = optional
- `APP_PATH` = path to APK. If not provided, uses:
  - `APP_PACKAGE` = `de.simplytest.simplyturn`
  - `APP_ACTIVITY` = `.MainActivity`

Run
```bash
mvn -q -DskipTests install
mvn -q test
```

Structure
- `src/test/java/pages/MemoryPage.java` – page object for grid, timer, turns, reset
- `src/test/java/support/DriverFactory.java` – driver setup
- `src/test/java/support/Hooks.java` – Cucumber hooks
- `src/test/java/steps/MemorySteps.java` – step definitions
- `src/test/resources/features/memory.feature` – scenarios
- `src/test/java/runner/CucumberTestRunner.java` – JUnit platform suite

Notes
- Locators use resource-ids like `de.simplytest.simplyturn:id/tile_r_c` from your XML.
- Add waits if flips/timer updates are flaky.
