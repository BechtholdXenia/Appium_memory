package support;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.BeforeAll;
import io.cucumber.java.AfterAll;

public class Hooks {
    @BeforeAll
    public static void beforeAll() {
        DriverFactory.getDriver();
    }

    @AfterAll
    public static void afterAll() {
        DriverFactory.quitDriver();
    }

    @Before
    public void beforeScenario() {
        // Ensure driver exists; do not recreate or relaunch app per scenario
        DriverFactory.getDriver();
    }

    @After
    public void afterScenario() {
        // Do not quit between scenarios to avoid app restarts
    }
}


