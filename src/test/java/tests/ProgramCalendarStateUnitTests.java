package tests;

import lib.ProgramCalendarState;
import lib.ProgramSelectionState;
import org.junit.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

/** Check the oracle's refusal conditions without a device, account or network. */
public class ProgramCalendarStateUnitTests {
    private static final String UID = "dedicated-offline-profile-123456789";

    private Map<String, Object> row(String id, int day, boolean complete, boolean active) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("program_id", id); row.put("title", id); row.put("membership_status", "secondary");
        row.put("current_program_day", day); row.put("status", complete ? "completed" : "in_progress");
        row.put("current_module_name", null); row.put("current_stage", day); row.put("total_stages", 60);
        row.put("total_program_stages", 60); row.put("progress_percent", complete ? 100 : 10);
        row.put("is_active", active);
        return row;
    }

    private ProgramCalendarState state(String time, String program, int day, boolean completed) throws Exception {
        Map<String, Object> question = new LinkedHashMap<>();
        question.put("id", "exercise_one"); question.put("headline", "Exact Practice");
        question.put("section", "Daily Practice"); question.put("completed", false);
        question.put("mandatory", false); question.put("modifiable", true); question.put("postponed", true);
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("programId", program); content.put("day", day); content.put("totalDays", 60);
        content.put("questions", new ArrayList<>(Collections.singletonList(question)));
        content.put("timezone", "Europe/Samara"); content.put("appBuild", "3623");
        OffsetDateTime clock = OffsetDateTime.parse(time);
        content.put("requestDate", clock.toLocalDate().toString());
        content.put("responseAtMs", clock.toInstant().toEpochMilli());
        Map<String, Object> selection = new LinkedHashMap<>();
        selection.put("main", null);
        selection.put("secondary", new ArrayList<>(Collections.singletonList(row(program, day, completed, true))));
        selection.put("active", program);
        return ProgramCalendarState.capture(UID, "com.vamapps.preprod.The-Coach", time, content,
                new ProgramSelectionState(selection));
    }

    private ProgramCalendarState beforeMove() throws Exception {
        ProgramCalendarState state = state("2026-11-26T23:59:00+04:00", "sex_skill_man", 7, false);
        state.raw().put("kind", "postponed"); state.raw().put("actionId", "exercise_one");
        return state;
    }

    private ProgramCalendarState afterMove() throws Exception {
        ProgramCalendarState state = state("2026-11-27T00:01:00+04:00", "sex_skill_man", 8, false);
        state.question("exercise_one").put("section", "To Catch-Up");
        state.question("exercise_one").put("postponed", false);
        return state;
    }

    private void rejects(String message, Runnable action) {
        try { action.run(); }
        catch (AssertionError failure) {
            Assert.assertTrue("Wrong failure: " + failure.getMessage(), failure.getMessage().contains(message));
            return;
        }
        Assert.fail("Expected rejection: " + message);
    }

    @Test public void aCalendarBoundaryNeedsNoTwentyFourHourDelay() throws Exception {
        afterMove().assertPostponedArrived(beforeMove());
    }

    @Test public void twentyThreeHoursOnTheSameDateIsInsufficient() throws Exception {
        ProgramCalendarState before = state("2026-11-26T00:01:00+04:00", "sex_skill_man", 7, false);
        ProgramCalendarState after = state("2026-11-26T23:01:00+04:00", "sex_skill_man", 8, false);
        rejects("real calendar day", () -> after.assertNextCalendarObservation(before));
    }

    @Test public void selectingTheNextProgramDayCannotReplaceCalendarRollover() throws Exception {
        ProgramCalendarState before = beforeMove();
        ProgramCalendarState after = state("2026-11-26T23:59:30+04:00", "sex_skill_man", 8, false);
        rejects("real calendar day", () -> after.assertNextCalendarObservation(before));
    }

    @Test public void profileBuildAndTimezoneMustStayBound() throws Exception {
        ProgramCalendarState before = beforeMove(), after = afterMove();
        after.raw().put("identityHash", "another-profile");
        rejects("profile changed", () -> after.assertNextCalendarObservation(before));
        after.raw().put("identityHash", before.raw().get("identityHash"));
        after.content().put("appBuild", "3625");
        rejects("build changed", () -> after.assertNextCalendarObservation(before));
        after.content().put("appBuild", "3623");
        after.content().put("timezone", "Asia/Dubai");
        rejects("timezone change", () -> after.assertNextCalendarObservation(before));
    }

    @Test public void aFutureDeviceClockCannotOverrideTheServerDate() throws Exception {
        ProgramCalendarState after = afterMove();
        after.raw().put("deviceTime", "2026-11-28T00:01:00+04:00");
        rejects("Device time differs", () -> new ProgramCalendarState(after.raw()));
    }

    @Test public void movedPracticeMustBeUniqueIncompleteAndInCatchUp() throws Exception {
        ProgramCalendarState before = beforeMove(), after = afterMove();
        after.question("exercise_one").put("section", "Daily Practice");
        rejects("outside To Catch-Up", () -> after.assertPostponedArrived(before));
        after.question("exercise_one").put("section", "To Catch-Up");
        after.question("exercise_one").put("completed", true);
        rejects("automatically completed", () -> after.assertPostponedArrived(before));
        after.question("exercise_one").put("completed", false);
        List<Map<String, Object>> questions = (List<Map<String, Object>>) after.content().get("questions");
        questions.add(new LinkedHashMap<>(questions.get(0)));
        rejects("absent or duplicated", () -> after.assertPostponedArrived(before));
    }

    @Test public void aPendingClockCannotPassAsArrived() throws Exception {
        ProgramCalendarState before = beforeMove(), after = afterMove();
        after.question("exercise_one").put("postponed", true);
        rejects("marker was not cleared", () -> after.assertPostponedArrived(before));
    }

    @Test public void unfinishedMandatoryContentRejectsBaseline() throws Exception {
        ProgramCalendarState before = beforeMove();
        Map<String, Object> mandatory = new LinkedHashMap<>(before.question("exercise_one"));
        mandatory.put("id", "required_lesson"); mandatory.put("mandatory", true);
        ((List<Map<String, Object>>) before.content().get("questions")).add(mandatory);
        rejects("other mandatory activity", () -> before.assertPostponedReady("exercise_one"));
    }

    @Test public void aCompletedProgramWithoutSuccessorStaysAtItsFinalDay() throws Exception {
        ProgramCalendarState before = state("2026-11-26T23:59:00+04:00", "art_of_attraction", 60, true);
        before.raw().put("kind", "completion");
        state("2026-11-27T00:01:00+04:00", "art_of_attraction", 60, true).assertCompletionAfterCalendar(before);
    }

    private ProgramCalendarState completedKeepHard() throws Exception {
        ProgramCalendarState before = state("2026-11-26T23:59:00+04:00", "keep_it_hard", 60, true);
        before.raw().put("kind", "completion");
        before.selection().secondary().add(row("overall_health", 7, false, false));
        return before;
    }

    private ProgramCalendarState continuedOverallHealth() throws Exception {
        ProgramCalendarState after = state("2026-11-27T00:01:00+04:00", "overall_health", 7, false);
        after.selection().secondary().add(row("keep_it_hard", 60, true, false));
        return after;
    }

    @Test public void continuationKeepsSourceAndExistingTargetProgress() throws Exception {
        continuedOverallHealth().assertCompletionAfterCalendar(completedKeepHard(), "any-program");
    }

    @Test public void lateContinuationCannotPassTheNextDayDeadline() throws Exception {
        ProgramCalendarState before = completedKeepHard();
        ProgramCalendarState after = state("2026-11-28T00:01:00+04:00", "overall_health", 7, false);
        after.selection().secondary().add(row("keep_it_hard", 60, true, false));
        rejects("first next calendar day", () -> after.assertCompletionAfterCalendar(before, "any-program"));
    }

    @Test public void anExistingContinuationCannotBeReset() throws Exception {
        ProgramCalendarState before = completedKeepHard(), after = continuedOverallHealth();
        after.selection().program("overall_health").put("current_program_day", 1);
        rejects("reset existing target", () -> after.assertCompletionAfterCalendar(before, "any-program"));
    }

    @Test public void aCompletedProgramWithSuccessorMustSwitch() throws Exception {
        ProgramCalendarState before = completedKeepHard();
        ProgramCalendarState after = state("2026-11-27T00:01:00+04:00", "keep_it_hard", 60, true);
        rejects("Wrong server Active", () -> after.assertCompletionAfterCalendar(before, "any-program"));
    }

    @Test public void aContinuationCannotLoseItsCompletedSource() throws Exception {
        ProgramCalendarState before = completedKeepHard(), after = continuedOverallHealth();
        after.selection().secondary().removeIf(row -> "keep_it_hard".equals(row.get("program_id")));
        rejects("lost or added unrelated", () -> after.assertCompletionAfterCalendar(before, "any-program"));
    }

    @Test public void inactiveProgramCanAdvanceAcrossItsModuleAtTheCalendarBoundary() throws Exception {
        ProgramCalendarState before = state("2026-11-26T23:59:00+04:00", "art_of_attraction", 60, true);
        before.raw().put("kind", "completion");
        Map<String, Object> oldKegel = row("kegel_journey", 7, false, false);
        oldKegel.put("current_module_name", "Module 1"); oldKegel.put("total_stages", 7);
        before.selection().secondary().add(oldKegel);
        ProgramCalendarState after = state("2026-11-27T00:01:00+04:00", "art_of_attraction", 60, true);
        Map<String, Object> newKegel = row("kegel_journey", 8, false, false);
        newKegel.put("current_module_name", "Module 2"); newKegel.put("current_stage", 1);
        newKegel.put("total_stages", 14); newKegel.put("progress_percent", 12);
        after.selection().secondary().add(newKegel);
        after.assertCompletionAfterCalendar(before);
    }

    @Test public void aCalendarChangeCannotResetInactiveProgressOrSkipExtraDays() throws Exception {
        ProgramCalendarState before = completedKeepHard(), after = continuedOverallHealth();
        after.selection().program("overall_health").put("current_program_day", 9);
        rejects("reset existing target", () -> after.assertCompletionAfterCalendar(before, "any-program"));
        after.selection().program("overall_health").put("current_program_day", 8);
        after.selection().program("overall_health").put("progress_percent", 5);
        rejects("percentage decreased", () -> after.assertCompletionAfterCalendar(before, "any-program"));
    }

    @Test public void continuationResumesTheCalendarAdvancedTargetInsteadOfResettingIt() throws Exception {
        ProgramCalendarState before = completedKeepHard();
        ProgramCalendarState after = state("2026-11-27T00:01:00+04:00", "overall_health", 8, false);
        after.selection().program("overall_health").put("progress_percent", 12);
        after.selection().secondary().add(row("keep_it_hard", 60, true, false));
        after.assertCompletionAfterCalendar(before, "any-program");
    }

    @Test public void multipleProgramKeepHardNeedsAnExplicitReviewedPolicy() throws Exception {
        ProgramCalendarState before = completedKeepHard(), after = continuedOverallHealth();
        rejects("Confirm Keep It Hard", () -> after.assertCompletionAfterCalendar(before));
    }

    @Test public void onlyProgramPolicyKeepsCompletedKeepHardWhenOtherProgramsAreSaved() throws Exception {
        ProgramCalendarState before = completedKeepHard();
        ProgramCalendarState after = state("2026-11-27T00:01:00+04:00", "keep_it_hard", 60, true);
        after.selection().secondary().add(row("overall_health", 8, false, false));
        after.assertCompletionAfterCalendar(before, "only-program");
    }

    @Test public void aSingleKeepHardStartsOverallHealthWithoutChoosingTheMultipleProgramPolicy() throws Exception {
        ProgramCalendarState before = state("2026-11-26T23:59:00+04:00", "keep_it_hard", 60, true);
        before.raw().put("kind", "completion");
        ProgramCalendarState after = state("2026-11-27T00:01:00+04:00", "overall_health", 1, false);
        after.selection().secondary().add(row("keep_it_hard", 60, true, false));
        after.assertCompletionAfterCalendar(before);
    }

    @Test public void squirtHasBothSexSpecificSuccessorsAndIsNotACalendarCase() throws Exception {
        Assert.assertEquals("sex_skill_man", ProgramCalendarState.successor("squirt_man"));
        Assert.assertEquals("sex_skill_app", ProgramCalendarState.successor("squirt_woman"));
        Assert.assertEquals("maintenance_pe", ProgramCalendarState.successor("last_longer"));
        Assert.assertEquals("for_her_retain", ProgramCalendarState.successor("for_her"));
        Assert.assertEquals("kegel_journey", ProgramCalendarState.successor("menopause_for_her"));
        ProgramCalendarState state = state("2026-11-26T23:59:00+04:00", "squirt_man", 60, true);
        rejects("immediately", state::assertCompletedReady);
    }

    @Test public void checkpointCannotOverwriteTheBaselineAndContainsNoUid() throws Exception {
        Path folder = Files.createTempDirectory("calendar-unit-");
        Path file = folder.resolve("before.json");
        try {
            ProgramCalendarState before = beforeMove();
            before.saveNew(file, "postponed", "exercise_one");
            Assert.assertFalse(new String(Files.readAllBytes(file), java.nio.charset.StandardCharsets.UTF_8).contains(UID));
            ProgramCalendarState restored = ProgramCalendarState.load(file);
            afterMove().assertPostponedArrived(restored);
            try { before.saveNew(file, "postponed", "exercise_one"); Assert.fail("Baseline was overwritten"); }
            catch (FileAlreadyExistsException expected) { /* Keep the original observation. */ }
        } finally { Files.deleteIfExists(file); Files.deleteIfExists(folder); }
    }
}
