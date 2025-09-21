package support;

import pages.MemoryPage;

import java.time.Duration;
import java.util.*;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;

public class MemorySolver {

    private static final class Pos {
        final int r, c;
        Pos(int r, int c) { this.r = r; this.c = c; }
    }

    private final Map<String, List<Pos>> memory = new HashMap<>();
    private final boolean[][] seen = new boolean[4][4];
    private final boolean[][] removed = new boolean[4][4];

    private final List<String> clickLog = new ArrayList<>();
    private long runStartMs;
    private int passes;

    public boolean solveAllPairs(MemoryPage p, Duration overallTimeout) {
        resetState();
        long deadline = System.currentTimeMillis() + overallTimeout.toMillis();
        int rows = p.getRowCount();
        int cols = p.getColCount();

        // Phase 1: unknown-first + immediate pair, two flips per turn
        List<Pos> route = buildSnakeRoute(rows, cols);
        int idx = 0;
        while (System.currentTimeMillis() < deadline) {
            if (p.countHiddenTiles() == 0) return true;

            Pos first = findNextUnknownHidden(p, route, idx);
            if (first == null) break; // move to known-pair phase
            String a = reveal(p, first, Duration.ofSeconds(2));
            if (a == null || p.isQuestion(a)) { idx = advanceIdx(route, idx, first); continue; }
            remember(first, a, p);

            // If mate known, take it immediately; else flip another unknown
            Pos mate = findAnotherHiddenPosFor(a, first, p);
            Pos second;
            if (mate != null) {
                second = mate;
            } else {
                second = findNextUnknownHidden(p, route, indexAfter(route, first));
            }

            if (second != null) {
                String b = reveal(p, second, Duration.ofSeconds(2));
                if (b != null && a.equals(b)) {
                    assertPersistentSolved(p, first, second, a);
                    removeBothFromMemory(a, first, second);
                    removed[first.r][first.c] = true;
                    removed[second.r][second.c] = true;
                } else {
                    if (b != null) ensureHide(p, second, b);
                    ensureHide(p, first, a);
                    if (b != null && !p.isQuestion(b)) remember(second, b, p);
                }
                idx = advanceIdx(route, idx, second);
            } else {
                // No candidate for second flip; hide first and continue
                ensureHide(p, first, a);
                idx = advanceIdx(route, idx, first);
            }
        }

        // Phase 2: exclusively open known pairs from memory
        Set<String> attemptedThisPhase = new HashSet<>();
        int safetyLoops = 0;
        while (System.currentTimeMillis() < deadline && safetyLoops++ < 100) {
            boolean progressed = false;
            cleanupAll(p);
            for (Pos pos : route) {
                if (removed[pos.r][pos.c]) continue;
                String symbol = symbolAt(pos);
                if (symbol == null) continue;
                List<Pos> list = memory.get(symbol);
                if (list == null) continue;
                Pos mate = null;
                for (Pos q : list) {
                    if ((q.r != pos.r || q.c != pos.c) && safeHidden(p, q.r, q.c)) { mate = q; break; }
                }
                if (mate == null) continue;
                String k1 = pos.r + "," + pos.c, k2 = mate.r + "," + mate.c;
                if (attemptedThisPhase.contains(k1) || attemptedThisPhase.contains(k2)) continue;
                attemptedThisPhase.add(k1); attemptedThisPhase.add(k2);
                String s1 = reveal(p, pos, Duration.ofSeconds(2));
                String s2 = reveal(p, mate, Duration.ofSeconds(2));
                if (s1 != null && s2 != null && s1.equals(s2)) {
                    assertPersistentSolved(p, pos, mate, s1);
                    removeBothFromMemory(s1, pos, mate);
                    removed[pos.r][pos.c] = true;
                    removed[mate.r][mate.c] = true;
                    progressed = true;
                } else {
                    if (s1 != null) ensureHide(p, pos, s1);
                    if (s2 != null) ensureHide(p, mate, s2);
                }
            }
            if (!progressed) break;
            if (p.countHiddenTiles() == 0) return true;
            passes++;
        }

        return p.countHiddenTiles() == 0;
    }

    private boolean claimAnyKnownPair(MemoryPage p) {
        for (Map.Entry<String, List<Pos>> e : memory.entrySet()) {
            List<Pos> list = e.getValue();
            Pos x = null, y = null;
            for (Pos pos : list) {
                if (p.isTileHidden(pos.r, pos.c)) {
                    if (x == null) x = pos;
                    else if (y == null) { y = pos; break; }
                }
            }
            if (x != null && y != null) {
                String s1 = reveal(p, x, Duration.ofSeconds(2));
                String s2 = reveal(p, y, Duration.ofSeconds(2));
                if (s1 != null && s2 != null && s1.equals(s2)) {
                    removeBothFromMemory(e.getKey(), x, y);
                } else {
                    if (s1 != null) ensureHide(p, x, s1);
                    if (s2 != null) ensureHide(p, y, s2);
                }
                return true;
            }
        }
        return false;
    }

    private void remember(Pos pos, String symbol, MemoryPage p) {
        seen[pos.r][pos.c] = true;
        List<Pos> list = memory.computeIfAbsent(symbol, k -> new ArrayList<>());
        boolean exists = false;
        for (Pos q : list) {
            if (q.r == pos.r && q.c == pos.c) { exists = true; break; }
        }
        if (!exists) list.add(pos);
        // Do not remove newly revealed entries; only clean up missing/cleared later
    }

    private void removeBothFromMemory(String symbol, Pos a, Pos b) {
        List<Pos> list = memory.get(symbol);
        if (list == null) return;
        Iterator<Pos> it = list.iterator();
        while (it.hasNext()) {
            Pos q = it.next();
            if ((q.r == a.r && q.c == a.c) || (q.r == b.r && q.c == b.c)) it.remove();
        }
        if (list.isEmpty()) memory.remove(symbol);
    }

    private void cleanupStale(List<Pos> list, MemoryPage p) {
        if (list == null) return;
        Iterator<Pos> it = list.iterator();
        while (it.hasNext()) {
            Pos q = it.next();
            if (!p.tileExists(q.r, q.c) || removed[q.r][q.c]) it.remove();
        }
    }

    private Pos findAnotherHiddenPosFor(String symbol, Pos except, MemoryPage p) {
        List<Pos> list = memory.get(symbol);
        if (list == null) return null;
        for (Pos q : list) {
            if ((q.r != except.r || q.c != except.c) && p.isTileHidden(q.r, q.c)) return q;
        }
        return null;
    }

    private Pos pickNextHiddenUnseen(MemoryPage p, int rows, int cols) {
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
            if (!seen[r][c] && p.isTileHidden(r, c)) return new Pos(r, c);
        }
        return null;
    }

    private Pos pickNextHiddenUnseen(MemoryPage p, int rows, int cols, Pos except) {
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
            if (r == except.r && c == except.c) continue;
            if (!seen[r][c] && p.isTileHidden(r, c)) return new Pos(r, c);
        }
        return null;
    }

    private Pos pickAnyHidden(MemoryPage p, int rows, int cols) {
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
            if (p.isTileHidden(r, c)) return new Pos(r, c);
        }
        return null;
    }

    private Pos pickAnyOtherHidden(MemoryPage p, int rows, int cols, Pos except) {
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
            if (r == except.r && c == except.c) continue;
            if (p.isTileHidden(r, c)) return new Pos(r, c);
        }
        return null;
    }

    private String reveal(MemoryPage p, Pos pos, Duration timeout) {
        long start = System.currentTimeMillis();
        boolean wasHidden = safeHidden(p, pos.r, pos.c);
        clickLog.add("CLICK " + pos.r + "," + pos.c);
        String result = p.tapUntilRevealed(pos.r, pos.c, timeout);
        long dur = System.currentTimeMillis() - start;
        System.out.println("[TRACE] REVEAL (" + pos.r + "," + pos.c + ") hiddenBefore=" + wasHidden + " result=" + result + " in " + dur + "ms");
        return result;
    }

    private void ensureHide(MemoryPage p, Pos pos, String symbol) {
        long start = System.currentTimeMillis();
        try {
            p.ensureTileHidden(pos.r, pos.c, symbol, Duration.ofSeconds(3));
        } catch (Exception ignored) {}
        long dur = System.currentTimeMillis() - start;
        boolean hiddenAfter = safeHidden(p, pos.r, pos.c);
        System.out.println("[TRACE] HIDE   (" + pos.r + "," + pos.c + ") hiddenAfter=" + hiddenAfter + " in " + dur + "ms");
    }

    private boolean isTracked(Pos pos) {
        return (pos.r == 0 && pos.c == 0) || (pos.r == 2 && pos.c == 2);
    }

    private boolean safeHidden(MemoryPage p, int r, int c) {
        if (!p.tileExists(r, c)) return false;
        return p.isTileHidden(r, c);
    }

    private void resetState() {
        for (int r = 0; r < 4; r++) Arrays.fill(seen[r], false);
        for (int r = 0; r < 4; r++) Arrays.fill(removed[r], false);
        memory.clear();
        clickLog.clear();
        runStartMs = System.currentTimeMillis();
        passes = 0;
    }

    private List<Pos> buildSnakeRoute(int rows, int cols) {
        List<Pos> route = new ArrayList<>(rows * cols);
        for (int r = 0; r < rows; r++) {
            if (r % 2 == 0) { for (int c = 0; c < cols; c++) route.add(new Pos(r, c)); }
            else { for (int c = cols - 1; c >= 0; c--) route.add(new Pos(r, c)); }
        }
        return route;
    }

    private void cleanupAll(MemoryPage p) {
        for (Map.Entry<String, List<Pos>> e : memory.entrySet()) cleanupStale(e.getValue(), p);
    }

    private String symbolAt(Pos pos) {
        for (Map.Entry<String, List<Pos>> e : memory.entrySet()) {
            for (Pos q : e.getValue()) if (q.r == pos.r && q.c == pos.c) return e.getKey();
        }
        return null;
    }

    private void assertPersistentSolved(MemoryPage p, Pos a, Pos b, String symbol) {
        for (int i = 0; i < 3; i++) {
            boolean sa = p.isTileSolvedPersistent(a.r, a.c);
            boolean sb = p.isTileSolvedPersistent(b.r, b.c);
            if (sa && sb) {
                System.out.println("[TRACE] CLEARED (" + a.r + "," + a.c + ") & (" + b.r + "," + b.c + ") symbol=" + symbol);
                return;
            }
            try { Thread.sleep(200); } catch (InterruptedException ignored) {}
        }
        byte[] shot = p.takeScreenshot();
        System.out.println("[TRACE] PERSISTENCE CHECK FAILED symbol=" + symbol + ", screenshotBytes=" + (shot == null ? 0 : shot.length));
        throw new AssertionError("Pair did not persist as solved");
    }

    private Pos findNextUnknownHidden(MemoryPage p, List<Pos> route, int startIdx) {
        for (int i = startIdx; i < route.size(); i++) {
            Pos pos = route.get(i);
            if (!seen[pos.r][pos.c] && safeHidden(p, pos.r, pos.c)) return pos;
        }
        return null;
    }

    private int indexAfter(List<Pos> route, Pos pos) {
        for (int i = 0; i < route.size(); i++) if (route.get(i).r == pos.r && route.get(i).c == pos.c) return i + 1;
        return 0;
    }

    private int advanceIdx(List<Pos> route, int idx, Pos last) {
        int j = indexAfter(route, last);
        return Math.max(idx + 1, j);
    }
}
