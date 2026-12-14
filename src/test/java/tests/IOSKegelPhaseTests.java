package tests;

import io.qameta.allure.Feature;
import io.qameta.allure.Issue;
import io.qameta.allure.junit4.DisplayName;
import lib.CoreTestCase;
import lib.Platform;
import lib.RestoringTestAction;
import lib.SimulatorTestIdentity;
import lib.TestData;
import lib.ui.KegelCasePageObject;
import lib.ui.factories.CoachFlowPageObjectFactory;
import lib.ui.factories.DailyPlanPageObjectFactory;
import lib.ui.ios.iOSDailyPlanPageObject;
import org.junit.Assert;
import org.junit.Test;

@Feature("Regular Kegel player")
public class IOSKegelPhaseTests extends CoreTestCase {
    @Override protected boolean isPlatformSupported() {
        return Platform.getInstance().isIOS();
    }

    @Test @Issue("COA-8089")
    @DisplayName("COA-8089 Contract and Relax alternate within one exercise")
    public void testCoa8089ExercisePhases() throws Exception {
        withPausedPlayer("COA-8089", iOSDailyPlanPageObject::assertContractionAndRelaxation);
    }

    @Test @Issue("COA-8091")
    @DisplayName("COA-8091 Changing the exercise while paused keeps the player paused")
    public void testCoa8091SwitchWhilePaused() throws Exception {
        withPausedPlayer("COA-8091", iOSDailyPlanPageObject::switchPausedExercise);
    }

    private void withPausedPlayer(String key, java.util.function.Consumer<iOSDailyPlanPageObject> scenario)
            throws Exception {
        KegelCasePageObject ui = new KegelCasePageObject(driver);
        TestData.TestAccount account = TestData.testModelAccount(key);
        String expectedUid = System.getenv("COACH_EXPECTED_ACCOUNT_UID");
        Assert.assertTrue("Configure the dedicated workout account UID", expectedUid != null && !expectedUid.isEmpty());
        iOSDailyPlanPageObject daily = (iOSDailyPlanPageObject) DailyPlanPageObjectFactory.get(driver);
        daily.closeKegelExerciseFlowIfPresent();
        ui.loginExistingAccount(CoachFlowPageObjectFactory.get(driver), account.getEmail(), account.getOtp());
        daily.openTodayTab();
        Assert.assertTrue("Unexpected workout account", expectedUid.equals(SimulatorTestIdentity.currentUid()));
        RestoringTestAction.run(() -> {
            ui.prepareProgram(daily, false);
            ui.openWorkout(false);
            io.qameta.allure.Allure.addAttachment("Regular workout", ui.text("regular.screen"));
            ui.startRegularPlayer();
            scenario.accept(daily);
        }, ui::restoreProgram);
    }
}
