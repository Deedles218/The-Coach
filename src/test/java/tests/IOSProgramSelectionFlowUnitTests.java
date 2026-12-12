package tests;

import lib.ui.ios.IOSProgramSelectionPageObject;
import org.junit.Assert;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;

/** Replays the native v3 card/footer contract, including the independent Skip action. */
public class IOSProgramSelectionFlowUnitTests {
    @Test public void freshPushPreparationReachesThePromptAfterMainAndSummary() {
        FlowDriver driver = new FlowDriver();
        driver.welcome = true;
        driver.notificationAfterSummary = true;
        PushOnboarding page = new PushOnboarding(driver);
        page.completeFreshJourneyToNotificationPermission();
        Assert.assertEquals(1, page.questionnaires);
        assertPushPromptPreserved(driver, 1);
    }

    @Test public void freshPushPreparationCanResumeTheMainIntroduction() {
        FlowDriver driver = new FlowDriver();
        driver.intro = true;
        driver.notificationAfterSummary = true;
        PushOnboarding page = new PushOnboarding(driver);
        page.completeFreshJourneyToNotificationPermission();
        Assert.assertEquals(0, page.questionnaires);
        assertPushPromptPreserved(driver, 1);
    }

    @Test public void freshPushPreparationCanResumeTheReadyRecommendation() {
        FlowDriver driver = new FlowDriver();
        driver.recommendation = true;
        driver.notificationAfterSummary = true;
        PushOnboarding page = new PushOnboarding(driver);
        page.completeFreshJourneyToNotificationPermission();
        Assert.assertEquals(0, page.questionnaires);
        assertPushPromptPreserved(driver, 1);
    }

    @Test public void anAlreadyOpenPushPromptDoesNotAssignAMainOrRestartTheQuestionnaire() {
        FlowDriver driver = new FlowDriver();
        driver.notification = true;
        PushOnboarding page = new PushOnboarding(driver);
        page.completeFreshJourneyToNotificationPermission();
        Assert.assertEquals(0, page.questionnaires);
        assertPushPromptPreserved(driver, 0);
    }

    @Test public void legacyFreshPushJourneyDoesNotInventAMainSelection() {
        FlowDriver driver = new FlowDriver();
        driver.welcome = true;
        PushOnboarding page = new PushOnboarding(driver);
        page.legacy = true;
        page.completeFreshJourneyToNotificationPermission();
        Assert.assertEquals(1, page.questionnaires);
        assertPushPromptPreserved(driver, 0);
    }

    @Test public void ordinaryDailyCannotStandInForAFreshPermissionJourney() {
        FlowDriver driver = new FlowDriver();
        driver.legacyDaily = true;
        try {
            new PushOnboarding(driver).completeFreshJourneyToNotificationPermission();
            Assert.fail("Ordinary Daily cannot prove a fresh notification prompt");
        } catch (org.openqa.selenium.TimeoutException expected) {
            Assert.assertTrue(driver.legacyDaily);
            Assert.assertEquals(0, driver.acceptedMains);
        }
    }

    @Test public void mandatoryEmailIsNotDismissedToFindAPushPrompt() {
        FlowDriver driver = new FlowDriver();
        driver.email = true;
        try {
            new PushOnboarding(driver).completeFreshJourneyToNotificationPermission();
            Assert.fail("An unrelated mandatory form cannot prove notification readiness");
        } catch (org.openqa.selenium.TimeoutException expected) {
            Assert.assertTrue(driver.email);
            Assert.assertEquals(0, driver.emailActions);
            Assert.assertEquals(0, driver.acceptedMains);
        }
    }

    private void assertPushPromptPreserved(FlowDriver driver, int acceptedMains) {
        Assert.assertEquals(acceptedMains, driver.acceptedMains);
        if (acceptedMains > 0) Assert.assertEquals("SKIP", driver.savedWith);
        Assert.assertTrue(driver.selected.isEmpty());
        Assert.assertTrue(driver.notification);
        Assert.assertEquals(0, driver.notificationCloses);
        Assert.assertEquals(0, driver.emailActions);
    }

    private static final class PushOnboarding extends lib.ui.ios.iOSOnboardingPageObject {
        private final FlowDriver flow;
        int questionnaires;
        boolean legacy;
        PushOnboarding(FlowDriver driver) { super(driver); this.flow = driver; }
        @Override public void completeNewUserJourneyToPaywall(String goal) {
            Assert.assertTrue("Only Welcome may start a fresh questionnaire", flow.welcome);
            questionnaires++;
            flow.welcome = false;
            if (legacy) flow.notification = true;
            else flow.intro = true;
        }
        @Override public org.openqa.selenium.support.ui.WebDriverWait createWait(long seconds) {
            org.openqa.selenium.support.ui.WebDriverWait wait = new org.openqa.selenium.support.ui.WebDriverWait(
                    driver, java.time.Duration.ofMillis(100));
            wait.pollingEvery(java.time.Duration.ofMillis(1));
            return wait;
        }
    }

    @Test public void newUserEmailPreparationAcceptsTheRecommendationAndStopsAtMandatoryEmail() {
        FlowDriver driver = new FlowDriver();
        driver.intro = true;
        lib.ui.ios.IOSEmailReleasePageObject email = emailPage(driver);
        Assert.assertEquals(0, email.finishNewUserOnboarding());
        Assert.assertEquals(1, driver.acceptedMains);
        Assert.assertEquals("SKIP", driver.savedWith);
        Assert.assertTrue(driver.selected.isEmpty());
        email.assertStage(lib.EmailEnforcementFixture.Stage.N);
        Assert.assertEquals(0, driver.emailActions);
    }

    @Test public void switchFixtureSavesOnlyItsTargetBeforeTheEmailRequest() {
        FlowDriver driver = new FlowDriver();
        driver.intro = true;
        lib.ui.ios.IOSEmailReleasePageObject screen = emailPage(driver);
        screen.finishNewUserOnboarding(Collections.singletonList("Program B"));
        Assert.assertEquals(Collections.singleton("Program B"), driver.selected);
        Assert.assertTrue(screen.needsNewUserEmail());
        Assert.assertEquals(0, driver.emailActions);
    }

    @Test public void himNewUserAcknowledgesTheProgramIntroductionBeforeMandatoryEmail() {
        String previousBundle = System.getProperty("ios.bundleId");
        try {
            System.setProperty("ios.bundleId", "com.vamapps.The-Coach");
            FlowDriver driver = new FlowDriver();
            driver.intro = true;
            driver.introductionAfterSummary = true;
            lib.ui.ios.IOSEmailReleasePageObject email = emailPage(driver);
            email.finishNewUserOnboarding();
            Assert.assertEquals(1, driver.acceptedMains);
            Assert.assertEquals(2, driver.programIntroductionAcknowledgements);
            email.assertStage(lib.EmailEnforcementFixture.Stage.N);
            Assert.assertEquals(0, driver.emailActions);
        } finally {
            if (previousBundle == null) System.clearProperty("ios.bundleId");
            else System.setProperty("ios.bundleId", previousBundle);
        }
    }

    @Test public void newUserEmailPreparationCanResumeTheReadyRecommendation() {
        FlowDriver driver = new FlowDriver();
        driver.recommendation = true;
        emailPage(driver).finishNewUserOnboarding();
        Assert.assertEquals(1, driver.acceptedMains);
        Assert.assertTrue(driver.email);
    }

    @Test public void notificationAfterSummaryIsClosedBeforeInspectingTheMandatoryEmailForm() {
        FlowDriver driver = new FlowDriver();
        driver.intro = true;
        driver.notificationAfterSummary = true;
        lib.ui.ios.IOSEmailReleasePageObject email = emailPage(driver);
        email.finishNewUserOnboarding();
        Assert.assertEquals(1, driver.acceptedMains);
        Assert.assertEquals(1, driver.notificationCloses);
        Assert.assertFalse(driver.notification);
        email.assertStage(lib.EmailEnforcementFixture.Stage.N);
        Assert.assertEquals(0, driver.emailActions);
    }

    @Test public void anObservedNotificationCanBeClosedOnAnOrdinaryLaunchWithoutChoosingAMain() {
        FlowDriver driver = new FlowDriver();
        driver.notification = true;
        lib.ui.ios.IOSEmailReleasePageObject email = emailPage(driver);
        email.reachDailyWithoutDismissingRequest();
        Assert.assertEquals(0, driver.acceptedMains);
        Assert.assertEquals(1, driver.notificationCloses);
        Assert.assertTrue(driver.email);
        Assert.assertEquals(0, driver.emailActions);
    }

    @Test public void notificationAndDiscoveryTourMayOpenMyProgramsBeforeTheMandatoryEmailForm() {
        FlowDriver driver = new FlowDriver();
        driver.intro = true;
        driver.notificationAfterSummary = true;
        driver.tourAfterNotification = true;
        lib.ui.ios.IOSEmailReleasePageObject email = emailPage(driver);
        email.finishNewUserOnboarding();
        Assert.assertEquals(1, driver.notificationCloses);
        Assert.assertEquals(1, driver.tourAcknowledgements);
        Assert.assertEquals(1, driver.selectorCloses);
        Assert.assertEquals(1, driver.acceptedMains);
        Assert.assertTrue(driver.selected.isEmpty());
        email.assertStage(lib.EmailEnforcementFixture.Stage.N);
        Assert.assertEquals(0, driver.emailActions);
    }

    @Test public void anAlreadyOpenMyProgramsSheetClosesWithoutAssigningAMainOrSubmittingEmail() {
        FlowDriver driver = new FlowDriver();
        driver.myPrograms = true;
        emailPage(driver).reachDailyWithoutDismissingRequest();
        Assert.assertEquals(1, driver.selectorCloses);
        Assert.assertEquals(0, driver.acceptedMains);
        Assert.assertTrue(driver.email);
        Assert.assertEquals(0, driver.emailActions);
    }

    @Test public void anAlreadyOpenMandatoryFormIsNeitherDismissedNorSubmitted() {
        FlowDriver driver = new FlowDriver();
        driver.email = true;
        emailPage(driver).finishNewUserOnboarding();
        Assert.assertEquals(0, driver.acceptedMains);
        Assert.assertEquals(0, driver.emailActions);
        Assert.assertTrue(driver.email);
    }

    @Test public void newUserWithNoEmailPromptDoesNotNeedAMailbox() {
        FlowDriver driver = new FlowDriver();
        driver.legacyDaily = true;
        Assert.assertFalse(emailPage(driver).needsNewUserEmail());
        Assert.assertEquals(0, driver.emailActions);
    }

    @Test public void optionalEmailClosesOnlyWithItsCross() {
        FlowDriver driver = new FlowDriver();
        driver.email = true;
        driver.emailCross = true;
        Assert.assertFalse(emailPage(driver).needsNewUserEmail());
        Assert.assertEquals(1, driver.emailActions);
        Assert.assertTrue(driver.legacyDaily);
    }

    @Test public void mandatoryEmailCannotBeSkippedOrMistakenForToday() {
        FlowDriver driver = new FlowDriver();
        driver.email = true;
        Assert.assertTrue(emailPage(driver).needsNewUserEmail());
        Assert.assertEquals(0, driver.emailActions);
        Assert.assertTrue(driver.email);
    }

    @Test public void legacyDailyDoesNotReceiveAnInventedMainSelection() {
        FlowDriver driver = new FlowDriver();
        driver.legacyDaily = true;
        Assert.assertEquals(0, emailPage(driver).finishNewUserOnboarding());
        Assert.assertEquals(0, driver.acceptedMains);
        Assert.assertTrue(driver.legacyDaily);
    }

    @Test public void ambiguousRecommendationFailsBeforeAssigningAnyMain() {
        FlowDriver driver = new FlowDriver();
        driver.recommendation = true;
        driver.duplicateRecommendation = true;
        try { emailPage(driver).finishNewUserOnboarding(); Assert.fail("Ambiguous Main accepted"); }
        catch (AssertionError expected) { Assert.assertTrue(expected.getMessage().contains("exactly one Main Journey")); }
        Assert.assertEquals(0, driver.acceptedMains);
        Assert.assertTrue(driver.recommendation);
    }

    private lib.ui.ios.IOSEmailReleasePageObject emailPage(FlowDriver driver) {
        return new lib.ui.ios.IOSEmailReleasePageObject(driver, "en", new lib.ui.ios.iOSOnboardingPageObject(driver));
    }

    @Test public void emptySelectionUsesSkipAndSummaryHasNoAddedOrEditAction() {
        FlowDriver driver = new FlowDriver();
        IOSProgramSelectionPageObject page = new IOSProgramSelectionPageObject(driver);
        page.selectOnly(Collections.emptyList());
        page.openSummary();
        Assert.assertEquals("SKIP", driver.savedWith);
        page.assertSummary("Main", Collections.emptyList(), Arrays.asList("Program B", "Program C"));
    }

    @Test public void deselectingOneOfTwoSavesExactlyOneAndUsesTheCountedContinue() {
        FlowDriver driver = new FlowDriver();
        IOSProgramSelectionPageObject page = new IOSProgramSelectionPageObject(driver);
        page.selectOnly(Arrays.asList("Program B", "Program C"));
        page.toggle("Program C");
        page.assertContinueCount(1);
        page.openSummary();
        Assert.assertEquals("Continue 1 selected", driver.savedWith);
        page.assertSummary("Main", Collections.singletonList("Program B"), Arrays.asList("Program B", "Program C"));
    }

    @Test public void twoSelectionsProduceTwoSeparateAddedEntries() {
        FlowDriver driver = new FlowDriver();
        IOSProgramSelectionPageObject page = new IOSProgramSelectionPageObject(driver);
        List<String> chosen = Arrays.asList("Program B", "Program C");
        page.selectOnly(chosen);
        page.openSummary();
        Assert.assertEquals("Continue 2 selected", driver.savedWith);
        page.assertSummary("Main", chosen, chosen);
    }

    @Test(expected = AssertionError.class) public void anEnabledEmptyContinueIsAContractFailure() {
        FlowDriver driver = new FlowDriver();
        driver.emptyContinueEnabled = true;
        new IOSProgramSelectionPageObject(driver).assertContinueCount(0);
    }

    @Test public void mainRadioSelectionCanChangeAndReturnToTheRecommendation() {
        FlowDriver driver = new FlowDriver();
        driver.mainPicker = true;
        IOSProgramSelectionPageObject page = new IOSProgramSelectionPageObject(driver);
        page.assertMainCatalog(mainCatalog(), "main");
        page.toggle("Alternative");
        Assert.assertEquals("Alternative", driver.mainChoice);
        page.toggle("Main");
        page.assertMainCatalog(mainCatalog(), "main");
    }

    @Test(expected = AssertionError.class) public void recommendedBadgeCannotSubstituteForASelectedMainRadio() {
        FlowDriver driver = new FlowDriver();
        driver.mainPicker = true;
        driver.mainChoice = "Alternative";
        new IOSProgramSelectionPageObject(driver).assertMainCatalog(mainCatalog(), "main");
    }

    @Test public void informationalDetailsRejectEveryAssignmentRouteIgnoringCase() {
        for (String action : Arrays.asList("Add and start today", "add to daily plan",
                "Make It My Main Journey", "sTaRt WiTh Last Longer")) {
            FlowDriver driver = new FlowDriver();
            driver.informationAction = action;
            try {
                new IOSProgramSelectionPageObject(driver).assertInformationalDetails();
                Assert.fail("An informational preview accepted an assignment action");
            } catch (AssertionError expected) {
                Assert.assertTrue(expected.getMessage().contains("Learn More must not launch or choose"));
            }
        }
    }

    @Test public void informationalDetailsAllowLearnMoreWithoutAssignment() {
        new IOSProgramSelectionPageObject(new FlowDriver()).assertInformationalDetails();
    }

    @Test public void hiddenAssignmentActionIsNotAnAvailableInformationControl() {
        FlowDriver driver = new FlowDriver();
        driver.informationAction = "START WITH Last Longer";
        driver.informationActionVisible = false;
        new IOSProgramSelectionPageObject(driver).assertInformationalDetails();
    }

    private static List<Map<String, Object>> mainCatalog() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String title : Arrays.asList("Main", "Alternative")) {
            Map<String, Object> row = new HashMap<>();
            row.put("program_id", title.equals("Main") ? "main" : "alternative");
            row.put("title", title);
            row.put("is_recommended", title.equals("Main"));
            rows.add(row);
        }
        return rows;
    }

    private static final class FlowDriver extends RemoteWebDriver {
        final Set<String> selected = new LinkedHashSet<>();
        boolean welcome, intro, recommendation, interstitial, email, legacyDaily, duplicateRecommendation;
        boolean emailCross;
        boolean notification, notificationAfterSummary;
        boolean programIntroduction, introductionAfterSummary;
        int programIntroductionAcknowledgements;
        boolean tourAfterNotification, discoveryTour, myPrograms;
        int acceptedMains, emailActions;
        int notificationCloses;
        int tourAcknowledgements, selectorCloses;
        boolean summary;
        boolean emptyContinueEnabled;
        boolean mainPicker;
        String mainChoice = "Main";
        String savedWith;
        String informationAction;
        boolean informationActionVisible = true;

        @Override public String getPageSource() {
            return programIntroductionAcknowledgements + ":" + tourAcknowledgements;
        }

        @Override public Object executeScript(String script, Object... args) {
            Assert.assertTrue("Only the observed My Programs sheet may be dismissed", myPrograms);
            Assert.assertEquals("mobile: tap", script);
            Map<?, ?> point = (Map<?, ?>) args[0];
            Assert.assertEquals(205, point.get("x"));
            Assert.assertEquals(206, point.get("y"));
            selectorCloses++;
            myPrograms = false;
            email = true;
            return null;
        }

        @Override public WebElement findElement(By by) {
            List<WebElement> found = findElements(by);
            if (found.isEmpty()) throw new NoSuchElementException(by.toString());
            return found.get(0);
        }

        @Override public List<WebElement> findElements(By by) {
            String locator = by.toString();
            String xpath = locator.startsWith("By.id: ") ? "//*[@name='" + locator.substring(7) + "']"
                    : locator.substring("By.xpath: ".length());
            StringBuilder xml = new StringBuilder("<App>");
            if (welcome) {
                xml.append(node("XCUIElementTypeButton", "START NOW", true));
            } else if (intro) {
                xml.append(node("XCUIElementTypeButton", "SHOW MY JOURNEY", true));
            } else if (recommendation) {
                xml.append("<XCUIElementTypeScrollView><XCUIElementTypeOther>")
                        .append(recommendationBlock("Main"));
                if (duplicateRecommendation) xml.append(recommendationBlock("Another Main"));
                xml.append("</XCUIElementTypeOther></XCUIElementTypeScrollView>")
                        .append(node("XCUIElementTypeButton", "SOUNDS GOOD", true))
                        .append(node("XCUIElementTypeButton", "CHOOSE A DIFFERENT JOURNEY", true));
            } else if (interstitial) {
                xml.append(node("XCUIElementTypeStaticText", "Your main journey is set: Main", true))
                        .append(node("XCUIElementTypeButton", "CHOOSE ADDITIONAL JOURNEYS", true));
            } else if (programIntroduction) {
                xml.append("<XCUIElementTypeOther>")
                        .append(node("XCUIElementTypeStaticText", programIntroductionAcknowledgements == 0
                                ? "Introducing your main program: Main" : "Here&apos;s how your Daily Plan works", true))
                        .append("<XCUIElementTypePageIndicator/>")
                        .append(node("XCUIElementTypeButton", "GOT IT", true))
                        .append("</XCUIElementTypeOther>");
            } else if (notification) {
                xml.append("<XCUIElementTypeOther>")
                        .append(node("XCUIElementTypeButton", "", true))
                        .append(node("XCUIElementTypeStaticText", "Allow notifications to stay on track", true))
                        .append(node("XCUIElementTypeButton", "Allow", true))
                        .append("</XCUIElementTypeOther>");
            } else if (discoveryTour) {
                xml.append(node("XCUIElementTypeStaticText", "Tap to explore more programs", true))
                        .append(node("XCUIElementTypeButton", "OK", true));
            } else if (myPrograms) {
                xml.append(node("XCUIElementTypeButton", "Sheet Grabber", true))
                        .append(node("XCUIElementTypeStaticText", "My programs", true));
            } else if (email) {
                if (emailCross) xml.append(node("XCUIElementTypeButton", "CloseRoundBlack", true));
                xml.append(node("XCUIElementTypeStaticText", "Enter your email to sync your progress", true))
                        .append(node("XCUIElementTypeTextField", "example@mail.com", true))
                        .append(node("XCUIElementTypeButton", "CONTINUE", false));
            } else if (legacyDaily) {
                xml.append("<XCUIElementTypeOther name='DailyDaySwitcherView'>")
                        .append(node("XCUIElementTypeStaticText", "Day 1 of 35", true))
                        .append("</XCUIElementTypeOther>")
                        .append(node("XCUIElementTypeButton", "Today", true));
            } else if (mainPicker) {
                xml.append(node("XCUIElementTypeStaticText", "Choose your main journey", true));
                for (String title : Arrays.asList("Main", "Alternative")) {
                    xml.append("<XCUIElementTypeOther><XCUIElementTypeOther><XCUIElementTypeOther><XCUIElementTypeImage/>");
                    if (mainChoice.equals(title)) {
                        xml.append("<XCUIElementTypeOther/><XCUIElementTypeOther><XCUIElementTypeOther/></XCUIElementTypeOther>");
                    } else {
                        xml.append("<XCUIElementTypeOther><XCUIElementTypeOther><XCUIElementTypeOther/></XCUIElementTypeOther></XCUIElementTypeOther>");
                    }
                    if (title.equals("Main")) xml.append(node("XCUIElementTypeStaticText", "RECOMMENDED", true));
                    xml.append("</XCUIElementTypeOther><XCUIElementTypeOther>")
                            .append(node("XCUIElementTypeStaticText", title, true))
                            .append(node("XCUIElementTypeStaticText", "Description", true))
                            .append("</XCUIElementTypeOther></XCUIElementTypeOther><XCUIElementTypeOther>")
                            .append(node("XCUIElementTypeButton", "LEARN MORE", true))
                            .append("</XCUIElementTypeOther></XCUIElementTypeOther>");
                }
                xml.append(node("XCUIElementTypeButton", "CHANGE MAIN JOURNEY", !mainChoice.equals("Main")));
                xml.append(node("XCUIElementTypeButton", "GO BACK", true));
            } else if (summary) {
                xml.append(node("XCUIElementTypeStaticText", "Your plan is ready", true));
                xml.append(node("XCUIElementTypeStaticText", "MAIN JOURNEY", true));
                xml.append(node("XCUIElementTypeStaticText", "Main", true));
                for (String title : selected) {
                    xml.append(node("XCUIElementTypeStaticText", title, true));
                    xml.append(node("XCUIElementTypeStaticText", "ADDED", true));
                }
                xml.append(node("XCUIElementTypeButton", "GO TO MY DAILY PLAN", true));
                xml.append(node("XCUIElementTypeStaticText", "You can change your journeys at any time.", true));
            } else {
                xml.append(node("XCUIElementTypeStaticText", "What else would you like to work on?", true));
                for (String title : Arrays.asList("Program B", "Program C")) {
                    xml.append("<XCUIElementTypeOther><XCUIElementTypeOther><XCUIElementTypeOther><XCUIElementTypeImage/>");
                    if (selected.contains(title)) xml.append(node("XCUIElementTypeStaticText", "✓", true));
                    xml.append("</XCUIElementTypeOther><XCUIElementTypeOther>")
                            .append(node("XCUIElementTypeStaticText", title, true))
                            .append(node("XCUIElementTypeStaticText", "Description", true))
                            .append("</XCUIElementTypeOther></XCUIElementTypeOther><XCUIElementTypeOther>")
                            .append(node("XCUIElementTypeButton", "LEARN MORE", true))
                            .append("</XCUIElementTypeOther></XCUIElementTypeOther>");
                }
                xml.append(node("XCUIElementTypeButton", selected.isEmpty() ? "Continue"
                        : "Continue " + selected.size() + " selected", !selected.isEmpty() || emptyContinueEnabled));
                xml.append(node("XCUIElementTypeButton", "SKIP", true));
            }
            if (informationAction != null) {
                String action = node("XCUIElementTypeButton", informationAction, true);
                xml.append(informationActionVisible ? action : action.replace("visible='true'", "visible='false'"));
            }
            xml.append("</App>");
            try {
                Object document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(
                        new ByteArrayInputStream(xml.toString().getBytes(StandardCharsets.UTF_8)));
                NodeList nodes = (NodeList) XPathFactory.newInstance().newXPath().evaluate(xpath, document, XPathConstants.NODESET);
                List<WebElement> found = new ArrayList<>();
                for (int i = 0; i < nodes.getLength(); i++) {
                    final Element node = (Element) nodes.item(i);
                    found.add(new RemoteWebElement() {
                        @Override public boolean isDisplayed() { return !"false".equals(node.getAttribute("visible")); }
                        @Override public boolean isEnabled() { return "true".equals(node.getAttribute("enabled")); }
                        @Override public String getAttribute(String key) { return node.getAttribute(key); }
                        @Override public org.openqa.selenium.Rectangle getRect() {
                            Assert.assertEquals("Sheet Grabber", node.getAttribute("name"));
                            return new org.openqa.selenium.Rectangle(new org.openqa.selenium.Point(120, 210),
                                    new org.openqa.selenium.Dimension(170, 5));
                        }
                        @Override public void click() {
                            String name = node.getAttribute("name");
                            if (intro && name.equals("SHOW MY JOURNEY")) {
                                intro = false; recommendation = true;
                            } else if (recommendation && name.equals("SOUNDS GOOD")) {
                                acceptedMains++; recommendation = false; interstitial = true;
                            } else if (interstitial && name.equals("CHOOSE ADDITIONAL JOURNEYS")) {
                                interstitial = false;
                            } else if (summary && name.equals("GO TO MY DAILY PLAN")) {
                                summary = false;
                                programIntroduction = introductionAfterSummary;
                                notification = notificationAfterSummary && !programIntroduction;
                                email = !notification && !programIntroduction;
                            } else if (programIntroduction && name.equals("GOT IT")) {
                                programIntroductionAcknowledgements++;
                                programIntroduction = programIntroductionAcknowledgements < 2;
                                email = !programIntroduction;
                            } else if (notification && name.isEmpty()) {
                                notification = false;
                                notificationCloses++;
                                discoveryTour = tourAfterNotification;
                                email = !discoveryTour;
                            } else if (discoveryTour && name.equals("OK")) {
                                discoveryTour = false;
                                tourAcknowledgements++;
                                myPrograms = true;
                            } else if (email && emailCross && name.equals("CloseRoundBlack")) {
                                emailActions++;
                                email = false;
                                legacyDaily = true;
                            } else if (email) {
                                emailActions++;
                                Assert.fail("New-user preparation must preserve the email request");
                            } else if (mainPicker && (name.equals("Main") || name.equals("Alternative"))) {
                                mainChoice = name;
                            } else if (name.startsWith("Program ")) {
                                if (!selected.add(name)) selected.remove(name);
                            } else {
                                Assert.assertTrue("Unexpected save control", "SKIP".equals(name) || name.startsWith("Continue "));
                                savedWith = name;
                                summary = true;
                            }
                        }
                    });
                }
                return found;
            } catch (Exception failure) { throw new AssertionError(failure); }
        }

        private static String node(String type, String name, boolean enabled) {
            return "<" + type + " name='" + name + "' label='" + name + "' visible='true' enabled='" + enabled + "'/>";
        }

        private static String recommendationBlock(String title) {
            return "<XCUIElementTypeOther>" + node("XCUIElementTypeStaticText", title, true)
                    + node("XCUIElementTypeStaticText", "Tagline", true)
                    + node("XCUIElementTypeStaticText", "Description", true) + "</XCUIElementTypeOther>";
        }
    }
}
