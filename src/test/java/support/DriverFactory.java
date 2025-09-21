package support;

import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.android.options.UiAutomator2Options;

import java.net.URL;
import java.time.Duration;

public class DriverFactory {
    private static final ThreadLocal<AndroidDriver> DRIVER = new ThreadLocal<>();

    public static AndroidDriver getDriver() {
        AndroidDriver driver = DRIVER.get();
        if (driver == null) {
            driver = createDriver();
            DRIVER.set(driver);
        }
        return driver;
    }

    public static AndroidDriver createDriver() {
        try {
            UiAutomator2Options options = new UiAutomator2Options();
            options.setPlatformName("Android");
            options.setAutomationName("UiAutomator2");

            String deviceName = getEnv("DEVICE_NAME", "Android Emulator");
            options.setDeviceName(deviceName);

            String platformVersion = System.getenv("PLATFORM_VERSION");
            if (platformVersion != null && !platformVersion.isEmpty()) {
                options.setPlatformVersion(platformVersion);
            }

            String udid = System.getenv("UDID");
            if (udid != null && !udid.isEmpty()) {
                options.setUdid(udid);
            }

            String avd = System.getenv("AVD");
            if (avd != null && !avd.isEmpty()) {
                options.setAvd(avd);
            }

            String appPath = System.getenv("APP_PATH");
            if (appPath != null && !appPath.isEmpty()) {
                options.setApp(appPath);
            } else {
                String appPackage = getEnv("APP_PACKAGE", "de.simplytest.simplyturn");
                String appActivity = getEnv("APP_ACTIVITY", ".MainActivity");
                options.setAppPackage(appPackage);
                options.setAppActivity(appActivity);
                options.setNoReset(true);
            }

            // Ensure emulator is not headless to see UI interactions
            options.setIsHeadless(false);

            options.setNewCommandTimeout(Duration.ofSeconds(120));

            URL serverUrl = new URL(getEnv("APPIUM_SERVER_URL", "http://127.0.0.1:4723"));
            AndroidDriver driver = new AndroidDriver(serverUrl, options);
            driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(2));
            return driver;
        } catch (Exception e) {
            throw new RuntimeException("Failed to create AndroidDriver", e);
        }
    }

    public static void quitDriver() {
        AndroidDriver driver = DRIVER.get();
        if (driver != null) {
            driver.quit();
            DRIVER.remove();
        }
    }

    private static String getEnv(String key, String def) {
        String v = System.getenv(key);
        return (v == null || v.isEmpty()) ? def : v;
    }
}


