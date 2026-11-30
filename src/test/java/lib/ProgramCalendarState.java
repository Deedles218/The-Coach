package lib;

import org.junit.Assert;
import org.openqa.selenium.json.Json;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;

/** A saved observation is a prerequisite, never a substitute for an actual calendar change. */
public final class ProgramCalendarState {
    private final Map<String, Object> value;

    public ProgramCalendarState(Map<String, Object> value) {
        this.value = value;
        Assert.assertEquals("Unknown calendar checkpoint schema", 1, number(value.get("version")));
        validateClock();
        selection().assertActive(program());
        selection().assertRoles(selection().mainId(), new ArrayList<>(selection().secondaryIds()));
    }

    public static ProgramCalendarState capture(String uid, String bundle, String deviceTime,
            Map<String, Object> content, ProgramSelectionState selection) throws Exception {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("version", 1);
        data.put("identityHash", identityHash(uid));
        data.put("bundle", bundle);
        data.put("deviceTime", deviceTime);
        data.put("content", content);
        // Keep only membership/progress; the API observation also contains private account data.
        Map<String, Object> membership = new LinkedHashMap<>();
        for (String key : Arrays.asList("main", "secondary", "active")) membership.put(key, selection.raw().get(key));
        data.put("selection", membership);
        return new ProgramCalendarState(data);
    }

    public static String identityHash(String uid) throws Exception {
        Assert.assertTrue("A dedicated profile UID is required", uid != null && uid.length() >= 20);
        byte[] bytes = MessageDigest.getInstance("SHA-256").digest(uid.getBytes(StandardCharsets.UTF_8));
        StringBuilder hash = new StringBuilder();
        for (byte b : bytes) hash.append(String.format(Locale.ROOT, "%02x", b & 255));
        return hash.toString();
    }

    public static ProgramCalendarState load(Path path) throws Exception {
        return new ProgramCalendarState(new Json().toType(
                new String(Files.readAllBytes(path), StandardCharsets.UTF_8), Map.class));
    }

    public void saveNew(Path path, String kind, String actionId) throws Exception {
        if ("postponed".equals(kind)) assertPostponedReady(actionId);
        else {
            Assert.assertEquals("Unknown calendar scenario", "completion", kind);
            assertCompletedReady();
        }
        value.put("kind", kind);
        if (actionId != null) value.put("actionId", actionId);
        if (path.toAbsolutePath().getParent() != null) Files.createDirectories(path.toAbsolutePath().getParent());
        Files.write(path, (new Json().toJson(value) + "\n").getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE_NEW);
    }

    public Map<String, Object> content() { return (Map<String, Object>) value.get("content"); }
    public ProgramSelectionState selection() { return new ProgramSelectionState((Map<String, Object>) value.get("selection")); }
    public String program() { return (String) content().get("programId"); }
    public String actionId() { return (String) value.get("actionId"); }
    public int day() { return number(content().get("day")); }
    public LocalDate date() { return OffsetDateTime.parse((String) value.get("deviceTime")).toLocalDate(); }
    public Map<String, Object> raw() { return value; }

    public Map<String, Object> question(String id) {
        List<Map<String, Object>> matches = new ArrayList<>();
        for (Map<String, Object> row : (List<Map<String, Object>>) content().get("questions"))
            if (id.equals(row.get("id"))) matches.add(row);
        Assert.assertEquals("Prepared activity is absent or duplicated: " + id, 1, matches.size());
        return matches.get(0);
    }

    private void validateClock() {
        Map<String, Object> content = content();
        OffsetDateTime device = OffsetDateTime.parse((String) value.get("deviceTime"));
        ZoneId zone = ZoneId.of((String) content.get("timezone"));
        Instant response = Instant.ofEpochMilli(((Number) content.get("responseAtMs")).longValue());
        Assert.assertTrue("Device time differs from the fresh server response",
                Math.abs(Duration.between(response, device.toInstant()).getSeconds()) <= 180);
        Assert.assertEquals("Device offset differs from its native timezone",
                zone.getRules().getOffset(device.toInstant()), device.getOffset());
        Assert.assertEquals("Native Today date differs from the actual device calendar",
                device.toLocalDate().toString(), content.get("requestDate"));
        Assert.assertEquals("Native Today date differs from the server calendar",
                response.atZone(zone).toLocalDate(), device.toLocalDate());
    }

    public void assertNextCalendarObservation(ProgramCalendarState before) {
        Assert.assertEquals("Calendar profile changed", before.value.get("identityHash"), value.get("identityHash"));
        Assert.assertEquals("Calendar app changed", before.value.get("bundle"), value.get("bundle"));
        Assert.assertEquals("Calendar build changed", before.content().get("appBuild"), content().get("appBuild"));
        Assert.assertEquals("A timezone change is not a calendar rollover",
                before.content().get("timezone"), content().get("timezone"));
        Assert.assertTrue("The real calendar day has not advanced", date().isAfter(before.date()));
    }

    public void assertPostponedPractice(String id) {
        Map<String, Object> row = question(id);
        Assert.assertEquals("Prepared practice must be modifiable", true, row.get("modifiable"));
        Assert.assertEquals("Prepared practice is already completed", false, row.get("completed"));
        Assert.assertEquals("Prepared practice has not been moved to tomorrow", true, row.get("postponed"));
        Assert.assertTrue("Prepared practice must be in Daily Practice or To Catch-Up",
                Arrays.asList("Daily Practice", "To Catch-Up").contains(row.get("section")));
    }

    public void assertPostponedReady(String id) {
        assertPostponedPractice(id);
        for (Map<String, Object> other : (List<Map<String, Object>>) content().get("questions")) {
            if (!id.equals(other.get("id")) && Boolean.TRUE.equals(other.get("mandatory")))
                Assert.assertEquals("Finish the other mandatory activity before waiting: " + other.get("headline"),
                        true, other.get("completed"));
        }
    }

    public void assertPostponedArrived(ProgramCalendarState before) {
        Assert.assertEquals("Expected a postponed-practice checkpoint", "postponed", before.value.get("kind"));
        before.assertPostponedReady(before.actionId());
        assertNextCalendarObservation(before);
        Assert.assertEquals("Check the first real day after postponement", before.date().plusDays(1), date());
        Assert.assertEquals("Postponement changed the active program", before.program(), program());
        selection().assertSameRoles(before.selection());
        Assert.assertEquals("Daily Plan did not advance one day", before.day() + 1, day());
        Map<String, Object> row = question(before.actionId());
        Assert.assertEquals("The moved activity title changed", before.question(before.actionId()).get("headline"), row.get("headline"));
        Assert.assertEquals("Moved practice is outside To Catch-Up", "To Catch-Up", row.get("section"));
        Assert.assertEquals("Moved practice was automatically completed", false, row.get("completed"));
        Assert.assertEquals("Yesterday's postponed marker was not cleared", false, row.get("postponed"));
        assertUnrelatedProgress(before, Collections.singleton(program()));
    }

    /** User-approved rules: calendar day for the four core pairs, immediate for Squirt. */
    public static String successor(String source) {
        switch (source) {
            case "last_longer": return "maintenance_pe";
            case "for_her": return "for_her_retain";
            case "menopause_for_her": return "kegel_journey";
            case "keep_it_hard": return "overall_health";
            case "squirt_woman": return "sex_skill_app";
            case "squirt_man": return "sex_skill_man";
            default: return null;
        }
    }

    public void assertCompletedReady() {
        Assert.assertFalse("Squirt continuation must be checked immediately after its final activity",
                program().startsWith("squirt_"));
        Assert.assertEquals("Complete the source program before waiting", "completed", selection().program(program()).get("status"));
        Assert.assertEquals("Completed program must remain on its final day", number(content().get("totalDays")), day());
    }

    public void assertCompletionAfterCalendar(ProgramCalendarState before) {
        assertCompletionAfterCalendar(before, null);
    }

    public void assertCompletionAfterCalendar(ProgramCalendarState before, String keepHardPolicy) {
        Assert.assertEquals("Expected a completed-program checkpoint", "completion", before.value.get("kind"));
        before.assertCompletedReady();
        assertNextCalendarObservation(before);
        String successor = successor(before.program());
        if ("keep_it_hard".equals(before.program()) && before.selection().programs().size() > 1) {
            Assert.assertTrue("Confirm Keep It Hard continuation policy for multiple saved programs (COA-7751): "
                            + "supply only-program or any-program after product clarification",
                    Arrays.asList("only-program", "any-program").contains(keepHardPolicy));
            if ("only-program".equals(keepHardPolicy)) successor = null;
        }
        if (successor != null)
            Assert.assertEquals("Check automatic continuation on its first next calendar day",
                    before.date().plusDays(1), date());
        String expected = successor == null ? before.program() : successor;
        selection().assertActive(expected);
        Assert.assertEquals("Today did not follow the continuation rule", expected, program());
        Set<String> ids = ids(before.selection());
        ids.add(expected);
        Assert.assertEquals("Continuation lost or added unrelated programs", ids, ids(selection()));
        Assert.assertEquals("Source completion/progress was lost", before.selection().progress(before.program()),
                selection().progress(before.program()));
        if (successor == null) {
            selection().assertSameRoles(before.selection());
            Assert.assertEquals("Completed program did not stay at its last day", before.day(), day());
        } else if (ids(before.selection()).contains(successor)) {
            assertCalendarProgressPreserved(before, successor, "Continuation reset existing target progress");
            Assert.assertEquals("Today did not resume the target's saved day",
                    number(selection().program(successor).get("current_program_day")), day());
        } else Assert.assertEquals("A new continuation must start at Day 1", 1, day());
        assertUnrelatedProgress(before, Collections.singleton(expected));
    }

    private void assertUnrelatedProgress(ProgramCalendarState before, Set<String> except) {
        Assert.assertTrue("Saved programs disappeared", ids(selection()).containsAll(ids(before.selection())));
        for (String id : ids(before.selection())) if (!except.contains(id))
            assertCalendarProgressPreserved(before, id, "Unrelated program progress changed: " + id);
    }

    private void assertCalendarProgressPreserved(ProgramCalendarState before, String id, String message) {
        Map<String, Object> old = before.selection().progress(id), current = selection().progress(id);
        if (old.equals(current)) return;
        if ("completed".equals(old.get("status"))) Assert.assertEquals(message, old, current);
        int oldDay = number(old.get("current_program_day")), currentDay = number(current.get("current_program_day"));
        long elapsedDays = java.time.temporal.ChronoUnit.DAYS.between(before.date(), date());
        Assert.assertTrue(message + ": only forward calendar advancement is allowed",
                currentDay > oldDay && currentDay <= oldDay + elapsedDays);
        Assert.assertEquals(message + ": program duration changed",
                old.get("total_program_stages"), current.get("total_program_stages"));
        Assert.assertTrue(message + ": percentage decreased or is outside its range",
                current.get("progress_percent") instanceof Number && old.get("progress_percent") instanceof Number
                        && ((Number) current.get("progress_percent")).doubleValue()
                        >= ((Number) old.get("progress_percent")).doubleValue()
                        && ((Number) current.get("progress_percent")).doubleValue() <= 100);
        Assert.assertTrue(message + ": status moved backwards",
                Objects.equals(old.get("status"), current.get("status"))
                        || "completed".equals(current.get("status"))
                        || "not_started".equals(old.get("status")) && "in_progress".equals(current.get("status")));
        if (current.get("current_stage") != null || current.get("total_stages") != null) {
            int stage = number(current.get("current_stage")), total = number(current.get("total_stages"));
            Assert.assertTrue(message + ": module stage is invalid", stage >= 1 && stage <= total);
        }
    }

    private static Set<String> ids(ProgramSelectionState state) {
        Set<String> ids = new LinkedHashSet<>();
        for (Map<String, Object> row : state.programs())
            Assert.assertTrue("Duplicate saved program", ids.add((String) row.get("program_id")));
        return ids;
    }

    private static int number(Object value) {
        Assert.assertTrue("Expected an integer calendar value", value instanceof Number
                && ((Number) value).doubleValue() == ((Number) value).intValue());
        return ((Number) value).intValue();
    }
}
