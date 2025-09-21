package pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.support.ui.FluentWait;

import java.time.Duration;
import java.util.function.Function;
import java.util.Objects;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.OutputType;

public class MemoryPage {
    private final WebDriver driver;
    private static final String APP_ID = "de.simplytest.simplyturn:id";

    public MemoryPage(WebDriver driver) {
        this.driver = driver;
    }

    public WebElement timer() {
        return driver.findElement(By.id(APP_ID + "/timer_text"));
    }

    public WebElement turns() {
        return driver.findElement(By.id(APP_ID + "/turn_counter_text"));
    }

    public WebElement resetButton() {
        return driver.findElement(By.id(APP_ID + "/reset_button"));
    }

    public WebElement tile(int row, int col) {
        String resId = String.format("%s/tile_%d_%d", APP_ID, row, col);
        return driver.findElement(By.id(resId));
    }

    public void tapTile(int row, int col) {
        tile(row, col).click();
    }

    public String tileText(int row, int col) {
        return tile(row, col).getText();
    }

    public String tileContentDesc(int row, int col) {
        return tile(row, col).getAttribute("contentDescription");
    }

    public boolean isTileTappable(int row, int col) {
        WebElement el = tile(row, col);
        String clickable = el.getAttribute("clickable");
        String enabled = el.getAttribute("enabled");
        return Objects.equals(clickable, "true") && Objects.equals(enabled, "true");
    }

    public boolean isTileSolvedPersistent(int row, int col) {
        // Heuristic: solved tiles are not tappable OR emoji remains revealed stably
        try {
            if (!isTileTappable(row, col)) return true;
            String before = tileText(row, col);
            if (isQuestion(before)) return false;
            String stable = waitForTextStability(row, col, before, Duration.ofMillis(1500), Duration.ofSeconds(3));
            return stable != null && stable.equals(before);
        } catch (NoSuchElementException e) {
            return true; // removed from DOM => solved
        } catch (Exception e) {
            return false;
        }
    }

    public String waitForTextStability(int row, int col, String expected, Duration stableFor, Duration timeout) {
        long end = System.currentTimeMillis() + timeout.toMillis();
        long stableUntil = -1L;
        while (System.currentTimeMillis() < end) {
            String t = tileText(row, col);
            if (!expected.equals(t)) return null;
            if (stableUntil < 0) stableUntil = System.currentTimeMillis() + stableFor.toMillis();
            if (System.currentTimeMillis() >= stableUntil) return expected;
            try { Thread.sleep(100); } catch (InterruptedException ignored) {}
        }
        return null;
    }

    public boolean isQuestion(String text) {
        return "❓".equals(text) || "?".equals(text);
    }

    public boolean isTileHidden(int row, int col) {
        return isQuestion(tileText(row, col));
    }

    public String waitUntilRevealed(int row, int col, Duration timeout) {
        FluentWait<WebDriver> wait = new FluentWait<>(driver)
                .withTimeout(timeout)
                .pollingEvery(Duration.ofMillis(100));
        return wait.until((Function<WebDriver, String>) d -> {
            String t = tileText(row, col);
            return isQuestion(t) ? null : t;
        });
    }

    public void waitUntilHidden(int row, int col, Duration timeout) {
        FluentWait<WebDriver> wait = new FluentWait<>(driver)
                .withTimeout(timeout)
                .pollingEvery(Duration.ofMillis(100));
        wait.until(d -> isTileHidden(row, col));
    }

    public void waitUntilTextNotEquals(int row, int col, String previousText, Duration timeout) {
        FluentWait<WebDriver> wait = new FluentWait<>(driver)
                .withTimeout(timeout)
                .pollingEvery(Duration.ofMillis(100));
        wait.until(d -> {
            String t = tileText(row, col);
            return !previousText.equals(t);
        });
    }

    public void ensureTileHidden(int row, int col, String revealedText, Duration timeout) {
        try {
            String current = tileText(row, col);
            if (isQuestion(current)) return;
            // Only wait for auto-hide; do not tap open tiles
            try {
                waitUntilTextNotEquals(row, col, revealedText, timeout);
            } catch (Exception ignored) {
                // If it stays open beyond timeout, continue without forcing a tap
            }
        } catch (Exception ignored) {
            // Element might be gone/hidden already; continue
        }
    }

    public String tapUntilRevealed(int row, int col, Duration timeout) {
        String before = tileText(row, col);
        if (!isQuestion(before)) return before;
        tapTile(row, col); // single tap only
        try {
            return waitUntilRevealed(row, col, timeout);
        } catch (Exception e) {
            return null; // did not reveal; caller will skip without re-clicking
        }
    }

    public String safeTapRevealWithRetries(int row, int col, int maxRetries) {
        for (int i = 0; i < maxRetries; i++) {
            if (!isTileHidden(row, col)) {
                // Already open (or solved), just return current
                String txt = tileText(row, col);
                if (!isQuestion(txt)) return txt;
            }
            String result = tapUntilRevealed(row, col, Duration.ofSeconds(2));
            if (result != null && !isQuestion(result)) return result;
            try { Thread.sleep(150); } catch (InterruptedException ignored) {}
        }
        return null;
    }

    public byte[] takeScreenshot() {
        if (driver instanceof TakesScreenshot) {
            return ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
        }
        return new byte[0];
    }

    public void tapReset() {
        resetButton().click();
    }

    public boolean isGridVisible() {
        return tile(0, 0).isDisplayed() && tile(3, 3).isDisplayed();
    }

    public boolean tileExists(int row, int col) {
        try {
            tile(row, col);
            return true;
        } catch (NoSuchElementException e) {
            return false;
        }
    }

    public int getRowCount() {
        return 4;
    }

    public int getColCount() {
        return 4;
    }

    public int countHiddenTiles() {
        int hidden = 0;
        for (int r = 0; r < getRowCount(); r++) {
            for (int c = 0; c < getColCount(); c++) {
                try {
                    if (isTileHidden(r, c)) hidden++;
                } catch (NoSuchElementException e) {
                    // treat missing tile as removed
                }
            }
        }
        return hidden;
    }
}


